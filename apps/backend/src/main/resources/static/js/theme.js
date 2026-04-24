(function () {
    const STORAGE_KEY = "nv-theme";

    function applyTheme(theme) {
        document.documentElement.setAttribute("data-theme", theme);
        try {
            localStorage.setItem(STORAGE_KEY, theme);
        } catch (e) {
            // ignore storage errors
        }

        document.querySelectorAll("[data-theme-toggle]").forEach((button) => {
            const icon = button.querySelector(".material-symbols-outlined");
            const label = button.querySelector("[data-theme-label]");
            const isDark = theme === "dark";

            button.setAttribute("aria-pressed", String(isDark));
            button.setAttribute("aria-label", isDark ? "Switch to light theme" : "Switch to dark theme");

            if (icon) {
                icon.textContent = isDark ? "light_mode" : "dark_mode";
            }
            if (label) {
                label.textContent = isDark ? "Light mode" : "Dark mode";
            }
        });
    }

    function getTheme() {
        try {
            return localStorage.getItem(STORAGE_KEY) || document.documentElement.getAttribute("data-theme") || "light";
        } catch (e) {
            return document.documentElement.getAttribute("data-theme") || "light";
        }
    }

    window.nimvaraTheme = {
        get: getTheme,
        set: applyTheme,
        toggle: function () {
            applyTheme(getTheme() === "dark" ? "light" : "dark");
        }
    };

    document.addEventListener("DOMContentLoaded", function () {
        applyTheme(getTheme());
        document.querySelectorAll("[data-theme-toggle]").forEach((button) => {
            button.addEventListener("click", function () {
                window.nimvaraTheme.toggle();
            });
        });
    });
})();
