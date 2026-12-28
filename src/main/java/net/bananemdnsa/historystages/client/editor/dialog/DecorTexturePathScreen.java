package net.bananemdnsa.historystages.client.editor.dialog;

import net.bananemdnsa.historystages.api.editor.widget.AbstractInputScreen;
import net.bananemdnsa.historystages.api.editor.widget.InputField;
import net.bananemdnsa.historystages.api.editor.widget.InputValues;
import net.bananemdnsa.historystages.data.graph.StageStyleValidator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.Consumer;

/**
 * A decoration picture typed by path, for a pack's own art that neither the aura tiles nor the
 * block and item lists show. Refuses a path the client has no texture for, so the author learns
 * about a typo here rather than from an empty spot on the map.
 */
public class DecorTexturePathScreen extends AbstractInputScreen {

    private final String current;
    private final Consumer<String> onAccept;

    public DecorTexturePathScreen(Screen parent, String current, Consumer<String> onAccept) {
        super(parent, Component.translatable("editor.historystages.graph.decor.texture_path.title"));
        this.current = current == null ? "" : current;
        this.onAccept = onAccept;
    }

    @Override
    protected int dialogWidth() { return 320; }

    @Override
    protected List<InputField> fields() {
        return List.of(InputField.text("path")
                .label(Component.translatable("editor.historystages.graph.decor.texture_path.label"))
                .hint(Component.translatable("editor.historystages.graph.decor.texture_path.hint"))
                .maxLength(256)
                .initial(current)
                .validator(this::check));
    }

    private Component check(String path) {
        String p = path.trim();
        if (p.isEmpty()) return Component.translatable("editor.historystages.input.empty");
        if (!StageStyleValidator.isTexturePath(p)) {
            return Component.translatable("editor.historystages.graph.decor.texture_path.invalid");
        }
        ResourceLocation rl = ResourceLocation.tryParse(p);
        if (rl == null || Minecraft.getInstance().getResourceManager().getResource(rl).isEmpty()) {
            return Component.translatable("editor.historystages.graph.decor.texture_path.missing");
        }
        return null;
    }

    @Override
    protected void onConfirm(InputValues values) {
        this.minecraft.setScreen(parent);
        onAccept.accept(values.getString("path").trim());
    }
}
