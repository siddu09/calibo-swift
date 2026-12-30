package pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.LocatorInfo;
import selfhealingHandler.ResilientLocator;
import com.microsoft.playwright.options.AriaRole;

public class LandingPage {
    private final Page page;

//    private final LocatorInfo navBar =
//            new LocatorInfo(
//                    "//div[@class='logo-wrapper jss18']",
//                    ".tlogo-wrapper jss18",
//                    ".tenant-admin-nav jss11"
//            );

    //todo add secondary and tertiary locators
//    private final LocatorInfo options =
//            new LocatorInfo(
//                    "//span/label[text()='Product Portfolios']",
//                    ".tlogo-wrapper jss18",
//                    ".tenant-admin-nav jss11"
//            );

    //todo add secondary and tertiary locators
    private final LocatorInfo headers =
            new LocatorInfo(
                    "//h1[text()='Product Portfolios']",
                    ".tlogo-wrapper jss18",
                    ".tenant-admin-nav jss11"
            );

    public LandingPage(Page page) {
        this.page = page;
    }

//    public void hoverOnNavigationBar()
//    {
//        SelfHealingLocator
//                .findElement(page, navBar)
//                .hover();
//        LoggerUtil.LOGGER.info("Hover on Navigation Bar");
//    }

    public Locator profileMenu(String label, double timeoutMs) {
        return new ResilientLocator(page, "Profile menu")
                .withFirstStrategyTimeout(timeoutMs)
                .byCss(".dropdown > li:has(img[src*='avatar'])")
                .byXPath("//div[contains(concat(' ',normalize-space(@class),' '),' dropdown ')]/li[.//img[contains(@class,'img-fluid')]]")
                .byRole(com.microsoft.playwright.options.AriaRole.BUTTON, label)
                .resolve();
    }

    public Locator logoutConfirmation() {
        return new ResilientLocator(page, "Logout confirmation")
                .byText("Are you sure you want to sign out?")
                .byRole(AriaRole.DIALOG, "")
                .byCss("[role='dialog']")
                .byXPath("//*[@role='dialog' and .//*[normalize-space()='Are you sure you want to sign out?']]")
                .byCss(".modal:has-text('Are you sure you want to sign out?')")
                .resolve();
    }

    public Locator confirmLogout() {
        return new ResilientLocator(page, "Confirm logout")
                .custom("Yes button in logout confirmation", () -> logoutConfirmation()
                        .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Yes").setExact(true)))
                .byXPath("//*[@role='dialog']//*[self::button or @role='button'][normalize-space()='Yes']")
                .byCss("[role='dialog'] button:has-text('Yes')")
                .byRole(AriaRole.BUTTON, "Yes")
                .byXPath("//button[normalize-space()='Yes']")
                .resolve();
    }

    public Locator logoutAction() {
        return new ResilientLocator(page, "Logout action")
                .custom("Logout link in profile menu", () -> page.locator(".user-logout-menu")
                        .getByText(java.util.regex.Pattern.compile("^(Log\\s*out|Sign\\s*out)$",
                                java.util.regex.Pattern.CASE_INSENSITIVE)))
                .byCss(".user-logout-menu a[href*='logout']")
                .byXPath("//*[@class='user-logout-menu' or contains(@class,'user-logout-menu')]//a[contains(translate(normalize-space(.),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'log out') or contains(translate(normalize-space(.),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'sign out')]")
                .byRole(AriaRole.LINK, "Log out")
                .byText("Log out")
                .resolve();
    }

    public Locator clickOnOptions(String option) {
        return new ResilientLocator(page, "Name")
                .byXPath("//span/label[text()='" + option + "']")
                .byText(option)
                .resolve();
    }

    public Locator hoverOnNavigationBar() {
        return new ResilientLocator(page, "Navigation menu")
                .custom("Navigation menu ready", () -> {
                    Locator navigation = page.locator("div.logo-wrapper");
                    navigation.waitFor();
                    return navigation;
                })
                .byXPath("//div[contains(concat(' ',normalize-space(@class),' '),' logo-wrapper ')]")
                .byXPath("//*[contains(@class,'logo')]")
                .byXPath("//nav | //header//a[1] | //*[contains(@class,'sidebar') or contains(@class,'side-nav')]")
                .resolve();
    }

    public Locator isLandedOnPage(String pageName) {
        return new ResilientLocator(page, "Name")
                .byXPath("//span/label[text()='" + pageName + "']")
                .resolve();
    }

}