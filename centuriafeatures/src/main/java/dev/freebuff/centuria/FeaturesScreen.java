package dev.freebuff.centuria;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.Consumer;

/**
 * Vanilla-styled "Features" screen, grouped into Lunar-style sections
 * (Visual / Camera / Movement). Each toggle is a classic options-style
 * button; toggling writes through to {@code config/centuriafeatures.json} so
 * the launcher's Features tab stays in sync.
 */
public final class FeaturesScreen extends Screen {

    /** One section: a small header label + a list of toggle buttons. */
    private record Section(String labelKey, List<ToggleDef> toggles) {
    }

    /** One ON/OFF toggle bound to a {@link FeatureState} field. */
    private record ToggleDef(String key,
                             java.util.function.BooleanSupplier getter,
                             java.util.function.Consumer<Boolean> setter) {
    }

    /** One section header to draw in {@link #render}. */
    private record SectionLabel(String key, int x, int y) {
    }

    private static final int BUTTON_W = 150;
    private static final int BUTTON_H = 20;
    private static final int ROW_H = 26;
    private static final int LABEL_H = 16;
    private static final int SECTION_GAP = 8;

    private static final List<Section> SECTIONS = List.of(
            new Section("centuria.features.section.visual", List.of(
                    new ToggleDef("centuria.features.fullbright",
                            FeatureState::fullbright, v -> FeatureState.get().fullbright = v),
                    new ToggleDef("centuria.features.nightvision",
                            FeatureState::nightvision, v -> FeatureState.get().nightvision = v),
                    new ToggleDef("centuria.features.nohurtcam",
                            FeatureState::nohurtcam, v -> FeatureState.get().nohurtcam = v))),
            new Section("centuria.features.section.camera", List.of(
                    new ToggleDef("centuria.features.zoom",
                            FeatureState::zoom, v -> FeatureState.get().zoom = v),
                    new ToggleDef("centuria.features.freelook",
                            FeatureState::freelook, v -> FeatureState.get().freelook = v))),
            new Section("centuria.features.section.movement", List.of(
                    new ToggleDef("centuria.features.togglesprint",
                            FeatureState::toggleSprint, v -> FeatureState.get().toggleSprint = v),
                    new ToggleDef("centuria.features.togglesneak",
                            FeatureState::toggleSneak, v -> FeatureState.get().toggleSneak = v))));

    private final Screen parent;
    private final List<SectionLabel> sectionLabels = new java.util.ArrayList<>();

    public FeaturesScreen(Screen parent) {
        super(Text.translatable("centuria.features.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.sectionLabels.clear();
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int y = 38;

        for (Section section : SECTIONS) {
            this.sectionLabels.add(new SectionLabel(section.labelKey(), left, y));
            y += LABEL_H;

            List<ToggleDef> toggles = section.toggles();
            for (int i = 0; i < toggles.size(); i += 2) {
                addToggle(left, y, toggles.get(i));
                if (i + 1 < toggles.size()) {
                    addToggle(right, y, toggles.get(i + 1));
                }
                y += ROW_H;
            }
            y += SECTION_GAP;
        }

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"),
                        b -> close())
                .dimensions(this.width / 2 - 100, y, 200, 20)
                .build());
    }

    /** One ON/OFF options-style button bound to a persisted toggle. */
    private void addToggle(int x, int y, ToggleDef def) {
        ButtonWidget button = ButtonWidget.builder(label(def.key(), def.getter().getAsBoolean()), b -> {
                    boolean now = !def.getter().getAsBoolean();
                    def.setter().accept(now);
                    b.setMessage(label(def.key(), now));
                    FeatureState.save();
                })
                .dimensions(x, y, BUTTON_W, BUTTON_H)
                .build();
        addDrawableChild(button);
    }

    private static Text label(String key, boolean on) {
        return Text.translatable(key).append(": ")
                .append(Text.translatable(on ? "options.on" : "options.off"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer,
                this.title, this.width / 2, 15, 0xFFFFFF);
        for (SectionLabel sectionLabel : this.sectionLabels) {
            context.drawTextWithShadow(this.textRenderer,
                    Text.translatable(sectionLabel.key()),
                    sectionLabel.x(), sectionLabel.y(), 0xA0A0A0);
        }

    }

    @Override
    public void close() {
        FeatureState.save();
        this.client.setScreen(this.parent);
    }
}
