(() => {
    const root = document.documentElement;
    const buttons = [...document.querySelectorAll('[data-theme-choice]')];
    const systemPreference = window.matchMedia('(prefers-color-scheme: dark)');
    const mobileViewport = window.matchMedia('(max-width: 760px)');

    let choice = root.dataset.themeChoice || 'system';

    const applyTheme = (nextChoice, persist = true) => {
        choice = nextChoice;
        const useSystemTheme = mobileViewport.matches || choice === 'system';
        const resolvedTheme = useSystemTheme ? (systemPreference.matches ? 'dark' : 'light') : choice;

        root.dataset.themeChoice = choice;
        root.dataset.theme = resolvedTheme;

        for (const button of buttons) {
            button.setAttribute('aria-pressed', String(button.dataset.themeChoice === choice));
        }

        if (persist) {
            try {
                localStorage.setItem('goowee-theme', choice);
            } catch (error) {
                // The selected theme remains active until the page is closed.
            }
        }
    };

    for (const button of buttons) {
        button.addEventListener('click', () => applyTheme(button.dataset.themeChoice));
    }

    systemPreference.addEventListener('change', () => {
        if (choice === 'system' || mobileViewport.matches) {
            applyTheme(choice, false);
        }
    });

    mobileViewport.addEventListener('change', () => applyTheme(choice, false));

    applyTheme(choice, false);
})();
