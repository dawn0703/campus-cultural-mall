const detail = document.querySelector('[data-product-id]');
if (detail) {
    const hero = detail.querySelector('.detail-hero');
    const thumbnails = [...detail.querySelectorAll('.detail-thumbnails a')];

    function showImage(link) {
        hero.href = link.href;
        const image = hero.querySelector('img');
        image.src = link.href;
        image.alt = link.getAttribute('aria-label');
        thumbnails.forEach(item => item.removeAttribute('aria-current'));
        link.setAttribute('aria-current', 'true');
    }

    thumbnails.forEach(link => link.addEventListener('click', event => {
        if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
        event.preventDefault();
        showImage(link);
    }));

    const select = detail.querySelector('#sku-select');
    const quantity = detail.querySelector('#sku-quantity');
    const add = detail.querySelector('#add-to-cart');
    const favorite = detail.querySelector('#add-favorite');
    const alert = detail.querySelector('#detail-alert');
    const confirmation = detail.querySelector('#cart-confirmation');
    let adding = false;

    function updateSelection() {
        const option = select.selectedOptions[0];
        const stock = Number(option.dataset.stock);
        detail.querySelector('#selected-price').textContent = `¥${option.dataset.price}`;
        const stockLabel = detail.querySelector('#selected-stock');
        stockLabel.textContent = stock > 0 ? `库存 ${stock} 件` : '暂时缺货';
        stockLabel.classList.toggle('sold-out', stock <= 0);
        if (quantity) {
            const limit = Math.min(stock, 99);
            quantity.max = limit;
            quantity.value = Math.max(1, Math.min(limit, quantity.valueAsNumber || 1));
            quantity.disabled = stock <= 0 || adding;
            add.disabled = stock <= 0 || adding;
        }
    }

    function showError(error, fallback) {
        const needsLogin = error?.status === 401 || error?.status === 403;
        alert.textContent = needsLogin ? '请登录后继续操作。' : (error?.message || fallback);
        alert.hidden = false;
        detail.querySelector('#login-hint').hidden = !needsLogin;
    }

    // SKU photos use the corresponding code in the gallery filename.
    function showSelectedSkuImage() {
        const code = select.selectedOptions[0]?.dataset.skuCode;
        if (!code) return;
        const filename = `sku-${code.toLowerCase()}.jpg`;
        const link = thumbnails.find(item => new URL(item.href).pathname.endsWith(`/${filename}`));
        if (link) {
            link.setAttribute('aria-label', select.selectedOptions[0].textContent.trim());
            showImage(link);
        }
    }

    select?.addEventListener('change', () => {
        updateSelection();
        showSelectedSkuImage();
    });
    if (select) showSelectedSkuImage();
    add?.addEventListener('click', async () => {
        alert.hidden = true;
        confirmation.hidden = true;
        if (!quantity.reportValidity()) return;
        const option = select.selectedOptions[0];
        const count = quantity.valueAsNumber;
        adding = true;
        select.disabled = true;
        updateSelection();
        try {
            await window.mallApi.request('/api/v1/cart/items', {
                method: 'POST', body: {skuId: Number(option.value), quantity: count}
            });
            confirmation.hidden = false;
            confirmation.querySelector('[role="status"]').textContent = `已加入购物车（${count} 件）。`;
        } catch (error) {
            showError(error, '加入购物车失败');
        } finally {
            adding = false;
            select.disabled = false;
            updateSelection();
        }
    });

    favorite?.addEventListener('click', async () => {
        alert.hidden = true;
        favorite.disabled = true;
        try {
            await window.mallApi.request(`/api/v1/favorites/${detail.dataset.productId}`, {method: 'PUT'});
            favorite.textContent = '已收藏';
            favorite.setAttribute('aria-live', 'polite');
        } catch (error) {
            showError(error, '收藏失败');
            favorite.disabled = false;
            return;
        }
        try {
            const result = await window.mallApi.request(`/api/v1/products/${detail.dataset.productId}`);
            detail.querySelector('#favorite-count').textContent = `♡ ${result.product.favoriteCount} 人收藏`;
        } catch {
            // The favorite is saved even if refreshing the total fails.
        }
    });
}
