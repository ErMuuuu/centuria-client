package dev.freebuff.core.ui;

import dev.freebuff.core.module.Category;
import dev.freebuff.core.module.Module;
import dev.freebuff.core.module.ModuleManager;
import dev.freebuff.core.render.RootCanvas;
import dev.freebuff.core.render.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * One ClickGUI panel: a category header, module rows, and the expanded
 * settings of the module the user opened.
 *
 * <p>Panels are draggable (header), scrollable (wheel while hovering) and
 * support per-panel expanded/collapsed state.</p>
 */
public final class CategoryPanel {

    private final Category category;
    private final List<ModuleRow> rows = new ArrayList<>();

    private float x;
    private float y;
    private boolean expanded = true;
    private float scroll;

    /** Row for a single module: name + enabled state + open/closed settings. */
    private static final class ModuleRow {
        final Module module;
        final List<SettingRow> settingRows = new ArrayList<>();
        final List<Float> heights = new ArrayList<>();
        boolean settingsOpen;

        ModuleRow(Module module) {
            this.module = module;
            rebuildSettings();
        }

        void rebuildSettings() {
            this.settingRows.clear();
            this.heights.clear();
            for (dev.freebuff.core.setting.Setting<?> s : this.module.getSettings()) {
                if (!s.isVisible()) {
                    continue;
                }
                SettingRow row = SettingRow.of(s);
                this.settingRows.add(row);
                this.heights.add(row.height());
            }
        }
    }

    public CategoryPanel(Category category, float x, float y) {
        this.category = category;
        this.x = x;
        this.y = y;
        for (Module m : ModuleManager.get().inCategory(category)) {
            this.rows.add(new ModuleRow(m));
        }
    }

    // -- geometry ---------------------------------------------------------

    /** @return the category this panel renders. */
    public Category category() {
        return this.category;
    }

    /** @return panel x position. */
    public float getX() {
        return this.x;
    }

    /** @return panel y position. */
    public float getY() {
        return this.y;
    }

    public void setPosition(float x, float y) {
        this.x = x;
        this.y = y;
    }

    /** @return true if the point is inside the header strip. */
    public boolean inHeader(float px, float py) {
        return px >= this.x && px <= this.x + Theme.PANEL_W
                && py >= this.y && py <= this.y + Theme.HEADER_H;
    }

    /** @return true if the point is inside the panel body. */
    public boolean isMouseOver(float px, float py) {
        if (!this.expanded) {
            return this.inHeader(px, py);
        }
        float h = this.contentHeight() + Theme.HEADER_H;
        return px >= this.x && px <= this.x + Theme.PANEL_W
                && py >= this.y && py <= this.y + h;
    }

    private float contentHeight() {
        float h = 0;
        for (ModuleRow row : this.rows) {
            h += Theme.ROW;
            if (row.settingsOpen) {
                for (float rh : row.heights) {
                    h += rh;
                }
            }
        }
        return h;
    }

    // -- behavior ---------------------------------------------------------

    /** @return true if the click was consumed. */
    public boolean mouseClicked(float px, float py, int button) {
        if (!this.isMouseOver(px, py)) {
            return false;
        }
        float innerY = this.y + Theme.HEADER_H - this.scroll;
        if (this.inHeader(px, py)) {
            if (button == 1) { // right click collapses/expands the panel
                this.expanded = !this.expanded;
                return true;
            }
            return true; // left click handled by the screen (panel dragging)
        }
        if (!this.expanded) {
            return false;
        }
        for (ModuleRow row : this.rows) {
            if (px >= this.x && px <= this.x + Theme.PANEL_W
                    && py >= innerY && py < innerY + Theme.ROW) {
                if (button == 0) {
                    row.module.toggle();
                } else if (button == 1) {
                    row.settingsOpen = !row.settingsOpen;
                    if (row.settingsOpen) {
                        row.rebuildSettings();
                    }
                }
                return true;
            }
            innerY += Theme.ROW;
            if (row.settingsOpen) {
                for (int i = 0; i < row.settingRows.size(); i++) {
                    SettingRow srow = row.settingRows.get(i);
                    float h = row.heights.get(i);
                    if (py >= innerY && py < innerY + h) {
                        if (srow.mouseClicked(visibleIndex(row, i),
                                this.x + 2, innerY, Theme.PANEL_W - 4, px, py, button)) {
                            return true;
                        }
                    }
                    innerY += h;
                }
            }
        }
        return false;
    }

    /** Resolves the module's actual Setting for a visible (filtered) row index. */
    private static dev.freebuff.core.setting.Setting<?> visibleIndex(ModuleRow row, int visibleIdx) {
        int count = -1;
        for (dev.freebuff.core.setting.Setting<?> s : row.module.getSettings()) {
            if (s.isVisible()) {
                count++;
                if (count == visibleIdx) {
                    return s;
                }
            }
        }
        return row.module.getSettings().get(0);
    }

    /** Ends slider drags in every row. */
    public void mouseReleased() {
        for (ModuleRow row : this.rows) {
            for (SettingRow srow : row.settingRows) {
                srow.mouseReleased();
            }
        }
    }

    /** Scrolls the panel content by {@code amount} (clamped). */
    public void scroll(float amount) {
        float max = Math.max(0, this.contentHeight() - 140.0f);
        this.scroll = Math.max(0, Math.min(max, this.scroll - amount));
    }

    // -- rendering ---------------------------------------------------------

    /** Renders header, module rows, and open setting rows. */
    public void render(RootCanvas canvas, float mouseX, float mouseY) {
        // Header first (the body clip region starts below it).
        canvas.rectRounded(this.x, this.y,
                Theme.PANEL_W, Theme.HEADER_H + (this.expanded ? Math.min(this.contentHeight(), 140.0f) : 0),
                Theme.RADIUS, Theme.PANEL_BG);
        canvas.rectRounded(this.x, this.y, Theme.PANEL_W, Theme.HEADER_H,
                Theme.RADIUS, Theme.PANEL_BG_TOP);
        canvas.rect(this.x, this.y + Theme.HEADER_H - 1, Theme.PANEL_W, 1,
                0xFF000000 | this.category.accentArgb);
        canvas.fonts().drawShadow(this.category.displayName, this.x + 6,
                this.y + (Theme.HEADER_H - Theme.FONT_SIZE) / 2f, Theme.FONT_SIZE, Theme.TEXT);

        if (this.expanded) {
            float bodyH = Math.min(this.contentHeight(), 140.0f);
            canvas.pushClip(this.x, this.y + Theme.HEADER_H, Theme.PANEL_W, bodyH);
        }

        // Rows
        if (this.expanded) {
            float innerY = this.y + Theme.HEADER_H - this.scroll;
            for (ModuleRow row : this.rows) {
                boolean hover = mouseX >= this.x && mouseX <= this.x + Theme.PANEL_W
                        && mouseY >= innerY && mouseY < innerY + Theme.ROW;
                if (hover) {
                    canvas.rect(this.x + 1, innerY, Theme.PANEL_W - 2, Theme.ROW, Theme.ROW_HOVER);
                }
                if (row.module.isEnabled()) {
                    canvas.rect(this.x + 1, innerY, 2, Theme.ROW, Theme.ENABLED_BAR);
                }
                canvas.fonts().drawShadow(row.module.getName(), this.x + 8,
                        innerY + (Theme.ROW - Theme.FONT_SMALL) / 2f,
                        Theme.FONT_SMALL, row.module.isEnabled() ? Theme.TEXT : Theme.TEXT_DIM);
                innerY += Theme.ROW;

                if (row.settingsOpen) {
                    for (int i = 0; i < row.settingRows.size(); i++) {
                        SettingRow srow = row.settingRows.get(i);
                        dev.freebuff.core.setting.Setting<?> s =
                                visibleIndex(row, i);
                        srow.render(canvas, s, this.x + 2, innerY, Theme.PANEL_W - 4,
                                mouseX, mouseY);
                        innerY += row.heights.get(i);
                    }
                }
            }
            canvas.popClip();
            canvas.rectRoundedOutline(this.x, this.y, Theme.PANEL_W,
                    Theme.HEADER_H + Math.min(this.contentHeight(), 140.0f),
                    Theme.RADIUS, Theme.PANEL_OUTLINE);
        } else {
            canvas.rectRoundedOutline(this.x, this.y, Theme.PANEL_W, Theme.HEADER_H,
                    Theme.RADIUS, Theme.PANEL_OUTLINE);
        }
    }
}
