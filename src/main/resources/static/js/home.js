const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');

for (const carousel of document.querySelectorAll('[data-carousel]')) {
    const slides = Array.from(carousel.querySelectorAll('.photo-slide'));
    const controls = carousel.querySelector('.photo-controls');
    const autoplay = controls.querySelector('[data-autoplay]');
    let index = 0;
    let playing = !reducedMotion.matches;
    let hovered = false;
    let timer;
    let transition = [];

    function show(step) {
        transition.forEach(animation => animation.cancel());
        transition = [];
        const previous = slides[index];
        index = (index + step + slides.length) % slides.length;
        const current = slides[index];
        for (const slide of slides) {
            slide.hidden = slide !== current;
            slide.setAttribute('aria-hidden', String(slide !== current));
        }
        if (reducedMotion.matches) return;

        previous.hidden = false;
        const offset = step * 18;
        const timing = {duration: 650, easing: 'cubic-bezier(.22,.61,.36,1)', fill: 'both'};
        const exit = previous.animate([
            {transform: 'translateX(0)', opacity: 1},
            {transform: `translateX(${-offset}%)`, opacity: 0}
        ], timing);
        const enter = current.animate([
            {transform: `translateX(${offset}%)`, opacity: 0},
            {transform: 'translateX(0)', opacity: 1}
        ], timing);
        transition = [exit, enter];
        exit.onfinish = () => {
            previous.hidden = true;
            transition.forEach(animation => animation.cancel());
            transition = [];
        };
    }

    function schedule() {
        window.clearTimeout(timer);
        if (!playing || hovered || carousel.contains(document.activeElement) || document.hidden) return;
        timer = window.setTimeout(() => {
            show(1);
            schedule();
        }, Number(carousel.dataset.carousel));
    }

    function updateAutoplay() {
        autoplay.textContent = playing ? 'Ⅱ' : '▶';
        autoplay.setAttribute('aria-label', playing ? '暂停轮播' : '开始轮播');
        schedule();
    }

    controls.addEventListener('click', (event) => {
        const button = event.target.closest('button');
        if (button === autoplay) {
            playing = !playing;
            updateAutoplay();
        } else if (button?.dataset.step) {
            show(Number(button.dataset.step));
            schedule();
        }
    });
    carousel.addEventListener('pointerenter', (event) => {
        if (event.pointerType !== 'mouse') return;
        hovered = true;
        schedule();
    });
    carousel.addEventListener('pointerleave', () => {
        hovered = false;
        schedule();
    });
    carousel.addEventListener('focusin', schedule);
    carousel.addEventListener('focusout', () => window.setTimeout(schedule, 0));
    document.addEventListener('visibilitychange', schedule);
    reducedMotion.addEventListener('change', () => {
        playing = !reducedMotion.matches;
        updateAutoplay();
    });
    controls.hidden = false;
    updateAutoplay();
}
