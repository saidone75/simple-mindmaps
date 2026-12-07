(() => {
    const messages = globalThis.mindMapMessages || {};
    globalThis.MindMapI18n = Object.freeze({
        t(key, ...arguments_) {
            const pattern = messages[key];
            if (typeof pattern !== 'string') {
                console.warn('Missing translation:', key);
                return key;
            }
            return pattern.replace(/\{(\d+)\}/g, (match, index) => String(arguments_[Number(index)] ?? match));
        }
    });
})();
