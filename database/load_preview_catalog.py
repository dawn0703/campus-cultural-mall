"""Prepare preview images and print SQL for the isolated campus_detail_preview database.

Run with Python and Pillow. Provide the new original photo directory and the
preview app's media directory. Apply the resulting SQL only to its preview DB.
"""
import argparse
import csv
from decimal import Decimal
from pathlib import Path

from PIL import Image, ImageFilter, ImageOps


def sql_text(value):
    return "CONVERT(X'" + value.encode('utf-8').hex() + "' USING utf8mb4)"


def cropped_photo(source, crop):
    with Image.open(source) as raw:
        photo = ImageOps.exif_transpose(raw).convert('RGB')
    left, top, right, bottom = map(float, crop.split(','))
    width, height = photo.size
    photo = photo.crop((round(left * width), round(top * height), round(right * width), round(bottom * height)))
    photo.thumbnail((1440, 1440), Image.Resampling.LANCZOS)
    return photo


def render(source, target, slug, crop):
    photo = cropped_photo(source, crop)
    photo.save(target / f'{slug}-detail.jpg', quality=90, optimize=True)
    foreground = ImageOps.contain(photo, (906, 752), Image.Resampling.LANCZOS)
    background = ImageOps.fit(photo, (960, 800), Image.Resampling.LANCZOS).filter(ImageFilter.GaussianBlur(32))
    cover = Image.blend(background, Image.new('RGB', background.size, '#f6f0e8'), 0.75)
    cover.paste(foreground, ((960 - foreground.width) // 2, (800 - foreground.height) // 2))
    cover.save(target / f'{slug}-cover.jpg', quality=88, optimize=True)


def product_sql(row, media_folder):
    slug = row['slug']
    code = 'DETAIL-' + slug.upper()
    name = sql_text(row['name'])
    description = sql_text(row['description'].replace(r'\n', '\n'))
    category, form = int(row['category_id']), int(row['form_id'])
    if row['previous_id']:
        item_id = int(row['previous_id'])
        yield f'SET @product_id = {item_id};'
    else:
        yield f'SET @product_id = (SELECT product_id FROM product_sku WHERE sku_code={sql_text(code + "-1")});'
        yield f"INSERT INTO product (category_id, form_id, name, description, status) SELECT {category}, {form}, {name}, {description}, 'ON_SALE' WHERE @product_id IS NULL;"
        yield 'SET @product_id = COALESCE(@product_id, LAST_INSERT_ID());'
    status = 'ON_SALE' if row['source'] else 'OFF_SALE'
    yield f"UPDATE product SET category_id={category}, form_id={form}, name={name}, description={description}, status='{status}' WHERE id=@product_id;"
    price = Decimal(row['price'])
    for index, variant in enumerate(row['variants'].split('|'), 1):
        label, stock = variant.split(':')
        variant_price = price * 2 if '套装' in label else price
        if index == 1 and row['previous_id']:
            yield f"UPDATE product_sku SET spec_label={sql_text(label)}, price={variant_price}, status='ACTIVE' WHERE product_id=@product_id ORDER BY id LIMIT 1;"
            continue
        yield (
            'INSERT INTO product_sku (product_id, sku_code, variant_code, spec_label, price, stock, status) '
            f"VALUES (@product_id, {sql_text(f'{code}-{index}')}, 'DETAIL-{index}', {sql_text(label)}, {variant_price}, {int(stock)}, 'ACTIVE') "
            "ON DUPLICATE KEY UPDATE spec_label=VALUES(spec_label), price=VALUES(price), status='ACTIVE';"
        )
    if row['source']:
        images = [(f'{slug}-cover.jpg', name), (f'{slug}-detail.jpg', name)]
        for index, _ in enumerate(variant_crops(row), 1):
            label = row['variants'].split('|')[index - 1].split(':')[0]
            images.append((f'sku-{code.lower()}-{index}.jpg', sql_text(label)))
        for sort, (filename, alt) in enumerate(images):
            url = sql_text(f'/media/{media_folder}/{filename}')
            yield (
                'INSERT INTO product_image (product_id, image_url, alt_text, sort_order) '
                f'VALUES (@product_id, {url}, {alt}, {sort}) '
                'ON DUPLICATE KEY UPDATE image_url=VALUES(image_url), alt_text=VALUES(alt_text);'
            )


def variant_crops(row):
    return row['variant_crops'].split('|') if row.get('variant_crops') else []


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('originals', type=Path)
    parser.add_argument('media_root', type=Path)
    parser.add_argument('--qinghai', action='store_true', help='Load the Qinghai catalog instead of the campus catalog')
    args = parser.parse_args()
    filename, media_folder = ('preview-qinghai-catalog.tsv', 'qinghai-updated') if args.qinghai else (
        'preview-catalog.tsv', 'campus-updated'
    )
    manifest = Path(__file__).with_name(filename)
    with manifest.open(encoding='utf-8', newline='') as source:
        rows = list(csv.DictReader(source, delimiter='\t'))
    target = args.media_root / media_folder
    target.mkdir(parents=True, exist_ok=True)
    for row in rows:
        if row['source']:
            source = args.originals / row['source']
            render(source, target, row['slug'], row['crop'])
            crops = variant_crops(row)
            if crops and len(crops) != len(row['variants'].split('|')):
                raise ValueError(f"Variant crops must match SKUs for {row['slug']}")
            for index, crop in enumerate(crops, 1):
                photo = cropped_photo(source, crop)
                photo.save(target / f"sku-detail-{row['slug']}-{index}.jpg", quality=92, optimize=True)
    print('SET NAMES utf8mb4;\nSTART TRANSACTION;')
    for row in rows:
        print('\n'.join(product_sql(row, media_folder)))
    print('COMMIT;')


if __name__ == '__main__':
    main()
