package net.bananemdnsa.historystages.client.editor.dialog;

import net.bananemdnsa.historystages.api.editor.widget.AbstractInputScreen;
import net.bananemdnsa.historystages.api.editor.widget.InputField;
import net.bananemdnsa.historystages.api.editor.widget.InputValues;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.network.serverbound.SaveStageGroupPacket;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/**
 * Asks for a new stage group's name; colour, preset and members are set in the groups screen.
 * The id the file uses is made from the name separately, so the name is free text.
 */
public class StageGroupEditScreen extends AbstractInputScreen {

    /** The group being edited, or null for a new one. */
    private final String groupId;
    private final GraphStageData.Group current;
    /** Gets the trimmed name. */
    private final Consumer<String> onAccept;

    public StageGroupEditScreen(Screen parent, Component title, String groupId, GraphStageData.Group current,
                                Consumer<String> onAccept) {
        super(parent, title);
        this.groupId = groupId;
        this.current = current;
        this.onAccept = onAccept;
    }

    @Override
    protected int dialogWidth() { return 300; }

    @Override
    protected List<InputField> fields() {
        return List.of(
                InputField.text("name")
                        .label(Component.translatable("editor.historystages.graph.group.name"))
                        .maxLength(SaveStageGroupPacket.MAX_NAME_LENGTH)
                        .initial(current == null ? "" : current.name)
                        .validator(this::checkName));
    }

    private Component checkName(String name) {
        if (name.trim().isEmpty()) return Component.translatable("editor.historystages.input.empty");
        if (GraphStageData.get().groupNameTaken(name, groupId)) {
            return Component.translatable("editor.historystages.graph.group.name_exists");
        }
        return null;
    }

    @Override
    protected void onConfirm(InputValues values) {
        // Back to the parent first: the callback may open a screen of its own.
        this.minecraft.setScreen(parent);
        onAccept.accept(values.getString("name").trim());
    }
}
