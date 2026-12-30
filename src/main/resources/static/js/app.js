const COLOR_SCHEME_KEY = "color-scheme";

function getMetaColorScheme() {
  return document.querySelector('meta[name="color-scheme"]');
}

function getSystemScheme() {
  return window.matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light";
}

function getStoredScheme() {
  try {
    const val = localStorage.getItem(COLOR_SCHEME_KEY);
    return val === "light" || val === "dark" ? val : null;
  } catch {
    return null;
  }
}

function getRenderedScheme() {
  return getStoredScheme() ?? getSystemScheme();
}

function syncThemeButtonLabel() {
  const btn = document.getElementById("theme-toggle-btn");
  if (!btn) {
    return;
  }
  const rendered = getRenderedScheme();
  const next = rendered === "dark" ? "light" : "dark";
  btn.setAttribute("aria-label", `Switch to ${next} theme (shortcut: t)`);
  const textSpan = btn.querySelector("[data-theme-label]");
  if (textSpan) {
    textSpan.textContent = rendered === "dark" ? "Light" : "Dark";
  }
}

function toggleColorScheme() {
  const meta = getMetaColorScheme();
  if (!meta) {
    return;
  }
  const system = getSystemScheme();
  const target = getRenderedScheme() === "dark" ? "light" : "dark";
  try {
    if (target !== system) {
      localStorage.setItem(COLOR_SCHEME_KEY, target);
      meta.content = target;
    } else {
      localStorage.removeItem(COLOR_SCHEME_KEY);
      meta.content = "light dark";
    }
  } catch {
    meta.content = target;
  }
  syncThemeButtonLabel();
}

function setupThemeToggle() {
  const btn = document.getElementById("theme-toggle-btn");
  if (btn) {
    btn.addEventListener("click", toggleColorScheme);
  }
  window.addEventListener("storage", (event) => {
    if (event.key === COLOR_SCHEME_KEY) {
      const meta = getMetaColorScheme();
      if (meta) {
        meta.content = event.newValue === "light" || event.newValue === "dark"
          ? event.newValue
          : "light dark";
      }
      syncThemeButtonLabel();
    }
  });
  window.matchMedia("(prefers-color-scheme: dark)").addEventListener("change", syncThemeButtonLabel);
  syncThemeButtonLabel();
}

function setupDialogLightDismissFallback() {
  if ("closedBy" in HTMLDialogElement.prototype) {
    return;
  }
  for (const dialog of document.querySelectorAll('dialog[closedby="any"]')) {
    dialog.addEventListener("click", (event) => {
      if (event.target !== dialog) {
        return;
      }
      const rect = dialog.getBoundingClientRect();
      const inside =
        rect.top <= event.clientY &&
        event.clientY <= rect.top + rect.height &&
        rect.left <= event.clientX &&
        event.clientX <= rect.left + rect.width;
      if (!inside) {
        dialog.close();
      }
    });
  }
}

function setupDialogButtons() {
  for (const trigger of document.querySelectorAll("[data-open-dialog]")) {
    trigger.addEventListener("click", () => {
      const targetId = trigger.getAttribute("data-open-dialog");
      const dialog = targetId ? document.getElementById(targetId) : null;
      if (dialog instanceof HTMLDialogElement && !dialog.open) {
        dialog.showModal();
      }
    });
  }
}

function setupPasswordReveal() {
  const toggleBtn = document.getElementById("toggle-password-visibility");
  const passwordInput = document.getElementById("current-password");
  if (!toggleBtn || !(passwordInput instanceof HTMLInputElement)) {
    return;
  }
  toggleBtn.addEventListener("click", () => {
    const showing = passwordInput.type === "text";
    passwordInput.type = showing ? "password" : "text";
    toggleBtn.textContent = showing ? "Show" : "Hide";
    toggleBtn.setAttribute("aria-pressed", String(!showing));
  });
}

function setupMobileNav() {
  const btn = document.getElementById("mobile-nav-toggle");
  const navList = document.getElementById("primary-nav-list");
  if (!btn || !navList) {
    return;
  }
  btn.addEventListener("click", () => {
    const expanded = btn.getAttribute("aria-expanded") === "true";
    btn.setAttribute("aria-expanded", String(!expanded));
    navList.classList.toggle("is-open", !expanded);
  });
}

function setupCopyButtons() {
  for (const btn of document.querySelectorAll("[data-copy-target]")) {
    btn.addEventListener("click", async () => {
      const targetId = btn.getAttribute("data-copy-target");
      const source = targetId ? document.getElementById(targetId) : null;
      if (!source) {
        return;
      }
      const text = source instanceof HTMLTextAreaElement ? source.value : source.textContent ?? "";
      try {
        await navigator.clipboard.writeText(text);
        const original = btn.textContent;
        btn.textContent = "Copied!";
        setTimeout(() => {
          btn.textContent = original;
        }, 1800);
      } catch {
        if (source instanceof HTMLTextAreaElement) {
          source.select();
        }
      }
    });
  }
}

function isEditableElement(target) {
  if (!(target instanceof HTMLElement)) {
    return false;
  }
  const tag = target.tagName;
  return tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT" || target.isContentEditable;
}

function setupKeyboardShortcuts() {
  let gPrefixTimestamp = 0;
  const routesByChord = {
    p: "/plan",
    l: "/logs",
    r: "/review",
    e: "/exams",
    g: "/gates",
    u: "/resources",
    s: "/stats",
    x: "/export"
  };

  document.addEventListener("keydown", (event) => {
    if (event.metaKey || event.ctrlKey || event.altKey || isEditableElement(event.target)) {
      return;
    }
    const key = event.key;
    const now = Date.now();

    if (now - gPrefixTimestamp < 900) {
      gPrefixTimestamp = 0;
      const destination = routesByChord[key.toLowerCase()];
      if (destination) {
        event.preventDefault();
        window.location.assign(destination);
        return;
      }
    }

    if (key === "g") {
      gPrefixTimestamp = now;
      return;
    }

    if (key === "t") {
      event.preventDefault();
      toggleColorScheme();
      return;
    }

    if (key === "?") {
      const dialog = document.getElementById("shortcuts-dialog");
      if (dialog instanceof HTMLDialogElement) {
        event.preventDefault();
        if (dialog.open) {
          dialog.close();
        } else {
          dialog.showModal();
        }
      }
      return;
    }

    if (key === "n") {
      const quickInput = document.querySelector("[data-primary-input]");
      if (quickInput instanceof HTMLElement) {
        event.preventDefault();
        quickInput.focus();
      }
    }
  });
}

function setupConfirmForms() {
  for (const form of document.querySelectorAll("form[data-confirm-message]")) {
    form.addEventListener("submit", (event) => {
      const msg = form.getAttribute("data-confirm-message");
      if (msg && !window.confirm(msg)) {
        event.preventDefault();
      }
    });
  }
}

document.addEventListener("DOMContentLoaded", () => {
  setupThemeToggle();
  setupDialogLightDismissFallback();
  setupDialogButtons();
  setupPasswordReveal();
  setupMobileNav();
  setupCopyButtons();
  setupConfirmForms();
  setupKeyboardShortcuts();
});
