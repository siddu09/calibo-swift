package pages.PRO.Features.Feature;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

public class FeatureRichTextPage {
    private final Page page;
    public FeatureRichTextPage(Page page) { this.page = page; }

    public Locator imageButton(String label) {
        String field = "#menu div.mt-3.pr-0:has(> .form-group > label:text-is('" + label + " (Optional)'))";
        return new ResilientLocator(page, "Acceptance Criteria image toolbar button")
                .byCss(field + " button:has(i[title='Image'])")
                .byCss(field + " .menu-bar button:has([title='Image'])")
                .byCss(field + " .rich-text-editor button:has(i:text-is('image'))")
                .byCss(field + " .group-editor-options button:has(i[title='Image'])")
                .byXPath("//*[@id='menu']//label[normalize-space()='" + label + " (Optional)']/parent::div/parent::div//button[i[@title='Image']]")
                .resolve();
    }

    public Locator editorImage(String label) {
        return page.locator("#menu div.mt-3.pr-0")
                .filter(new Locator.FilterOptions().setHas(page.getByText(label + " (Optional)",
                        new Page.GetByTextOptions().setExact(true))))
                .locator(".tiptap img").first();
    }

    public Locator savedImage(String label) {
        return new ResilientLocator(page, "Saved Acceptance Criteria image")
                .byXPath("//label[normalize-space()='" + label + "']/parent::div//img")
                .byCss("div:has(> label:text-is('" + label + "')) img")
                .byXPath("//label[normalize-space()='" + label + "']/following-sibling::*//img")
                .byCss("label:text-is('" + label + "') + div img")
                .byXPath("//*[self::label][normalize-space()='" + label + "']/..//img[@src]")
                .resolve();
    }

    public Locator richEditor(String label) {
        String row = "div.mt-3.pr-0:has(> .form-group > label:text-is('" + label + " (Optional)'))";
        return new ResilientLocator(page, "Acceptance Criteria rich editor")
                .byCss(row + " .rich-text-editor")
                .byCss(row + " .custome-rich-text-editor")
                .byXPath("//label[normalize-space()='" + label + " (Optional)']/../..//*[contains(concat(' ',@class,' '),' rich-text-editor ')]")
                .byCss(row + " .text-editor-width > div")
                .byCss(row + " div:has(> .menu-bar):has(.tiptap)")
                .resolve();
    }

    public Locator tableTool(String label, String title) {
        Locator editor = richEditor(label);
        return new ResilientLocator(page, "Acceptance Criteria " + title)
                .custom("Toolbar title", () -> editor.locator("button:has(i[title='" + title + "']), button[title='" + title + "']"))
                .custom("Menu bar title", () -> editor.locator(".menu-bar button").filter(new Locator.FilterOptions().setHas(editor.locator("i[title='" + title + "']"))))
                .custom("Title on button or icon", () -> editor.locator("[title='" + title + "']").locator("xpath=ancestor-or-self::button[1]"))
                .custom("Toolbar button XPath", () -> editor.locator("xpath=.//button[@title='" + title + "' or i[@title='" + title + "']]"))
                .custom("Menu title owner", () -> editor.locator(".menu-bar [title='" + title + "']").locator("xpath=ancestor-or-self::button[1]"))
                .resolve();
    }

    public Locator editorTable(String label) { return richEditor(label).locator(".tiptap table"); }
    public Locator tableCells(String label) { return editorTable(label).locator("tr > th, tr > td"); }
    public Locator savedTable(String label) {
        return new ResilientLocator(page, "Saved Acceptance Criteria table")
                .byXPath("//label[normalize-space()='" + label + "']/..//table")
                .byCss("div:has(> label:text-is('" + label + "')) table")
                .byXPath("//label[normalize-space()='" + label + "']/following-sibling::*//table")
                .byCss("label:text-is('" + label + "') + div table")
                .byXPath("//label[normalize-space()='" + label + "']/parent::*//table[tbody]")
                .resolve();
    }

    public Locator formatButton(String label, String title) {
        Locator editor = richEditor(label);
        String icon = java.util.Map.of("Bold", "format_bold", "Italic", "format_italic",
                "Underline", "format_underlined", "Strikethrough", "strikethrough_s").get(title);
        return new ResilientLocator(page, "Acceptance Criteria format " + title)
                .custom("Stable format icon text", () -> editor.locator("button:has(i:text-is('" + icon + "'))"))
                .custom("Format icon in toolbar", () -> editor.locator(".menu-bar button:has(i:text-is('" + icon + "'))"))
                .custom("Grouped format icon", () -> editor.locator(".group-editor-options button:has(i:text-is('" + icon + "'))"))
                .custom("Material format icon owner", () -> editor.locator("i.material-icons:text-is('" + icon + "')").locator(".."))
                .custom("Format text XPath", () -> editor.locator("xpath=.//button[i[normalize-space()='" + icon + "']]"))
                .resolve();
    }

    public Locator codeBlockButton(String label) {
        Locator editor = richEditor(label);
        String icon = "code";
        return new ResilientLocator(page, "Acceptance Criteria format " + "Code block")
                .custom("Stable format icon text", () -> editor.locator("button:has(i:text-is('" + icon + "'))"))
                .custom("Format icon in toolbar", () -> editor.locator(".menu-bar button:has(i:text-is('" + icon + "'))"))
                .custom("Grouped format icon", () -> editor.locator(".group-editor-options button:has(i:text-is('" + icon + "'))"))
                .custom("Material format icon owner", () -> editor.locator("i.material-icons:text-is('" + icon + "')").locator(".."))
                .custom("Format text XPath", () -> editor.locator("xpath=.//button[i[normalize-space()='" + icon + "']]"))
                .resolve();
    }

    public Locator historyButton(String label, String action) {
        Locator editor = richEditor(label);
        String icon = action.toLowerCase(java.util.Locale.ROOT);
        return new ResilientLocator(page, "Acceptance Criteria format " + action)
                .custom("Stable format icon text", () -> editor.locator("button:has(i:text-is('" + icon + "'))"))
                .custom("Format icon in toolbar", () -> editor.locator(".menu-bar button:has(i:text-is('" + icon + "'))"))
                .custom("Grouped format icon", () -> editor.locator(".group-editor-options button:has(i:text-is('" + icon + "'))"))
                .custom("Material format icon owner", () -> editor.locator("i.material-icons:text-is('" + icon + "')").locator(".."))
                .custom("Format text XPath", () -> editor.locator("xpath=.//button[i[normalize-space()='" + icon + "']]"))
                .resolve();
    }

    public Locator alignmentButton(String label, String title) {
        Locator editor = richEditor(label);
        String icon = java.util.Map.of("right", "format_align_right", "center", "format_align_center",
                "left", "format_align_left", "justify", "format_align_justify").get(title);
        return new ResilientLocator(page, "Acceptance Criteria format " + title)
                .custom("Stable format icon text", () -> editor.locator("button:has(i:text-is('" + icon + "'))"))
                .custom("Format icon in toolbar", () -> editor.locator(".menu-bar button:has(i:text-is('" + icon + "'))"))
                .custom("Grouped format icon", () -> editor.locator(".group-editor-options button:has(i:text-is('" + icon + "'))"))
                .custom("Material format icon owner", () -> editor.locator("i.material-icons:text-is('" + icon + "')").locator(".."))
                .custom("Format text XPath", () -> editor.locator("xpath=.//button[i[normalize-space()='" + icon + "']]"))
                .resolve();
    }

    public Locator savedFormattedText(String label, String tag, String text) {
        return new ResilientLocator(page, "Saved Acceptance Criteria " + tag + " text")
                .byXPath("//label[normalize-space()='" + label + "']/..//" + tag + "[normalize-space()='" + text + "']")
                .byCss("div:has(> label:text-is('" + label + "')) " + tag + ":text-is('" + text + "')")
                .byXPath("//label[normalize-space()='" + label + "']/following-sibling::*//" + tag + "[normalize-space()='" + text + "']")
                .byCss("label:text-is('" + label + "') + div " + tag + ":text-is('" + text + "')")
                .byXPath("//label[normalize-space()='" + label + "']/parent::div/descendant::" + tag + "[text()='" + text + "']")
                .resolve();
    }

    public Locator savedCodeBlock(String label, String text) {
        return savedFormattedText(label, "code", text).locator("xpath=parent::pre");
    }

    public Locator editorContent(String label) {
        return richEditor(label).locator(".tiptap[contenteditable='true']");
    }
}
