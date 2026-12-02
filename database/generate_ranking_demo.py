#!/usr/bin/env python3
"""Create reproducible, synthetic per-product ranking totals for the local preview."""
import random
from collections import Counter
from pathlib import Path

rng = random.Random(1202)
products = (1, 3, 4, 8, 10, 19, 23, 28, 30, 35, 42, 46, 47, 48)
weights = (12, 10, 5, 6, 4, 6, 5, 4, 8, 3, 3, 15, 8, 11)
favorites, sales = Counter(), Counter()
for _ in range(140):
    saved = set(rng.choices(products, weights, k=rng.randint(1, 5)))
    favorites.update(saved)
    if rng.random() < .48:
        sku_product = rng.choice(sorted(saved)) if rng.random() < .75 else rng.choice(products)
        sales[sku_product] += rng.choice((1, 1, 1, 2, 3))
path = Path(__file__).resolve().parents[1] / 'runtime' / 'ranking-demo.tsv'
path.parent.mkdir(parents=True, exist_ok=True)
path.write_text('# product_id\tfavorites\tcompleted_units\n' + ''.join(
    f'{p}\t{favorites[p]}\t{sales[p]}\n' for p in products), encoding='utf-8')
print(f'Wrote synthetic ranking totals for {len(products)} products to {path}')
