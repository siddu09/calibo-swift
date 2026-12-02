package UI.PRO.utils;

import com.microsoft.playwright.Page;

/** Identifies the PRO category page without changing shared browser behavior. */
public final class ProCategorySession {
    private static final ThreadLocal<Page> activePage = new ThreadLocal<>();

    private ProCategorySession() {}

    public static void register(Page page) {
        activePage.set(page);
    }

    public static boolean owns(Page page) {
        return activePage.get() == page;
    }

    public static void clear() {
        activePage.remove();
    }
}
