(() => {
  let preference = "system";
  try {
    const stored = globalThis.localStorage.getItem("algostreamz.theme");
    if (stored === "light" || stored === "dark" || stored === "system") {
      preference = stored;
    }
  } catch {
    // Use the system preference when storage is unavailable.
  }
  const theme =
    preference === "system"
      ? globalThis.matchMedia("(prefers-color-scheme: dark)").matches
        ? "dark"
        : "light"
      : preference;
  globalThis.document.documentElement.setAttribute("data-theme", theme);
  globalThis.document
    .querySelector('meta[name="theme-color"]')
    ?.setAttribute("content", theme === "dark" ? "#0B0F19" : "#F8FAFC");
})();
