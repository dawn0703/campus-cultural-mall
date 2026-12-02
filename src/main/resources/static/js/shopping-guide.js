const guide = document.querySelector('#shopping-guide');
const guideForm = guide.querySelector('#guide-form');
const guideInput = guide.querySelector('#guide-question');
const guideStatus = guide.querySelector('#guide-status');
const guideSubmit = guideForm.querySelector('[type=submit]');
const transcript = guide.querySelector('#guide-transcript');
const history = [];
const designLink = document.querySelector('#guide-design');
function storeDesignIdea(idea) {
    try { sessionStorage.setItem('kunlun-design-idea', idea.slice(0, 90)); } catch { /* Workshop still opens without prefill. */ }
}
designLink.addEventListener('click', () => storeDesignIdea(guideInput.value.trim()));

function addBubble(role, text, products = []) {
    const bubble = document.createElement('article');
    bubble.className = `guide-bubble guide-bubble-${role}`;
    const message = document.createElement('p');
    message.textContent = text;
    bubble.append(message);
    if (products.length) {
        const list = document.createElement('ul');
        list.className = 'guide-product-list';
        for (const product of products) {
            const row = document.createElement('li');
            const link = document.createElement('a');
            link.href = `/products/${product.id}`;
            const image = document.createElement('img');
            image.src = product.coverUrl;
            image.alt = '';
            const details = document.createElement('span');
            const name = document.createElement('strong');
            name.textContent = product.name;
            const option = document.createElement('small');
            option.textContent = `¥${product.price} · ${product.spec} · 有货 ${product.stock} 件`;
            details.append(name, option);
            link.append(image, details);
            row.append(link);
            list.append(row);
        }
        bubble.append(list);
    }
    transcript.append(bubble);
    transcript.scrollTop = transcript.scrollHeight;
    return bubble;
}

const launch = document.querySelector('#open-guide');
let drag;
let suppressClick = false;

function clampPosition(value, limit, size) {
    const margin = Math.max(0, Math.min(8, (limit - size) / 2));
    return Math.max(margin, Math.min(value, limit - size - margin));
}

launch.addEventListener('pointerdown', event => {
    if (!event.isPrimary || event.button !== 0 || drag) return;
    const rect = launch.getBoundingClientRect();
    suppressClick = false;
    drag = {id: event.pointerId, x: event.clientX, y: event.clientY, rect, moved: false, top: launch.style.top};
    launch.setPointerCapture(event.pointerId);
});

launch.addEventListener('pointermove', event => {
    if (drag?.id !== event.pointerId) return;
    const dx = event.clientX - drag.x;
    const dy = event.clientY - drag.y;
    if (!drag.moved && Math.hypot(dx, dy) < 7) return;
    drag.moved = true;
    launch.classList.add('is-dragging');
    launch.style.right = 'auto';
    launch.style.bottom = 'auto';
    launch.style.left = `${clampPosition(drag.rect.left + dx, document.documentElement.clientWidth, drag.rect.width)}px`;
    launch.style.top = `${clampPosition(drag.rect.top + dy, innerHeight, drag.rect.height)}px`;
});

function finishDrag(event) {
    if (drag?.id !== event.pointerId) return;
    if (drag.moved) {
        suppressClick = true;
        if (event.type === 'pointerup') {
            const rect = launch.getBoundingClientRect();
            launch.dataset.side = rect.left + rect.width / 2 < document.documentElement.clientWidth / 2 ? 'left' : 'right';
        } else {
            launch.style.top = drag.top;
        }
        launch.style.left = '';
        launch.style.right = '';
        launch.style.bottom = launch.style.top ? 'auto' : '';
        launch.classList.remove('is-dragging');
    }
    const tap = !drag.moved && event.type === 'pointerup' && event.pointerType === 'touch';
    drag = undefined;
    if (tap) openGuide();
}

function openGuide() {
    if (!guide.open) {
        guide.showModal();
        guideInput.focus();
    }
}

for (const type of ['pointerup', 'pointercancel', 'lostpointercapture']) {
    launch.addEventListener(type, finishDrag);
}

window.addEventListener('resize', () => {
    if (launch.style.top && !drag) {
        launch.style.top = `${clampPosition(parseFloat(launch.style.top), innerHeight, launch.offsetHeight)}px`;
    }
});

launch.addEventListener('click', event => {
    if (suppressClick && event.detail !== 0) return;
    openGuide();
});

guideForm.querySelectorAll('[data-question]').forEach(button => {
    button.addEventListener('click', () => {
        if (guideSubmit.disabled) return;
        const question = button.dataset.question;
        guideInput.value = question;
        guideForm.requestSubmit();
    });
});

guideForm.addEventListener('submit', async event => {
    event.preventDefault();
    const question = guideInput.value.trim();
    if (!question || guideSubmit.disabled) return;
    if (/(帮我设计|设计一|生成一|设计文创|生成文创|做成.{0,8}(书签|徽章|明信片)|想做.{0,8}(书签|徽章|明信片))/u.test(question)) {
        addBubble('user', question);
        guideInput.value = '';
        const bubble = addBubble('assistant', '这个点子可以去文创工坊试一试。选个风格和形式，LuLu 会把它排成一张概念图。');
        const link = document.createElement('a');
        link.href = designLink.href;
        link.textContent = '带着创意去工坊 →';
        link.addEventListener('click', () => storeDesignIdea(question));
        bubble.append(link);
        transcript.scrollTop = transcript.scrollHeight;
        return;
    }
    guideSubmit.disabled = true;
    history.push({role: 'user', content: question});
    addBubble('user', question);
    guideInput.value = '';
    guideStatus.textContent = 'LuLu 正在想怎么搭配…';
    try {
        const result = await window.mallApi.request('/api/v1/shopping-guide', {
            method: 'POST', body: {question, history: history.slice(-8, -1)}
        });
        const source = result.source === 'deepseek' ? 'DeepSeek 智能搭配' : '商城目录推荐';
        addBubble('assistant', `${result.reply}（${source}）`, result.items);
        history.push({role: 'assistant', content: result.reply});
        if (history.length > 8) history.splice(0, history.length - 8);
    } catch {
        addBubble('assistant', 'LuLu 刚才没连上，再试一次吧。');
    } finally {
        guideStatus.textContent = '';
        guideSubmit.disabled = false;
        guideInput.focus();
    }
});
