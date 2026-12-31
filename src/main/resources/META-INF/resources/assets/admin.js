function setEditing(item, editing) {
    const form = item.querySelector('.edit-form');
    const toggle = item.querySelector('[data-edit]');
    form.hidden = !editing;
    toggle.setAttribute('aria-expanded', String(editing));
    if (editing) {
        form.elements.url.select();
    } else {
        form.reset();
        toggle.focus();
    }
}

async function copyLink(button) {
    const link = button.closest('.url-item').querySelector('.short-link');
    try {
        await navigator.clipboard.writeText(link.href);
        button.textContent = 'Copied';
    } catch {
        button.textContent = 'Copy failed';
    }
    clearTimeout(button.resetTimer);
    button.resetTimer = setTimeout(() => (button.textContent = 'Copy link'), 2000);
}

document.addEventListener('click', (event) => {
    const button = event.target.closest('button');
    if (!button) {
        return;
    }
    const item = button.closest('.url-item');
    if (button.matches('[data-copy]')) {
        copyLink(button);
    } else if (button.matches('[data-edit]')) {
        setEditing(item, item.querySelector('.edit-form').hidden);
    } else if (button.matches('[data-cancel]')) {
        setEditing(item, false);
    }
});

document.addEventListener('keydown', (event) => {
    const form = event.target.closest('.edit-form');
    if (form && event.key === 'Escape') {
        setEditing(form.closest('.url-item'), false);
    }
});

document.addEventListener('submit', (event) => {
    const code = event.target.dataset.deleteCode;
    if (code && !confirm(`Delete /${code}? The short URL and its QR code will stop working.`)) {
        event.preventDefault();
        return;
    }
    event.submitter?.setAttribute('disabled', '');
});

window.addEventListener('pageshow', () => {
    document.querySelectorAll('button[type="submit"]:disabled').forEach((button) => (button.disabled = false));
});

if (navigator.clipboard) {
    document.querySelectorAll('[data-copy]').forEach((button) => (button.hidden = false));
}
