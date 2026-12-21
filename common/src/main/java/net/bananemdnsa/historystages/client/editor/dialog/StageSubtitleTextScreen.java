package net.bananemdnsa.historystages.client.editor.dialog;

import net.bananemdnsa.historystages.api.editor.widget.FormattedTextScreen;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/**
 * Edits the one-line graph subtitle shown under a stage's name in the player tooltip. Same rich
 * text dialog as the description, so {@code &} codes look the same in both. Opened for a whole
 * selection, it starts from the clicked stage's text and writes the result to all of them.
 */
public class StageSubtitleTextScreen extends FormattedTextScreen {

    private final String stageId;
    private final int count;

    public StageSubtitleTextScreen(Screen parent, String stageId, boolean individual, int count, Consumer<String> onSave) {
        super(parent,
                Component.translatable("editor.historystages.graph.subtitle.title"),
                current(stageId, individual),
                Component.translatable("editor.historystages.graph.subtitle.hint").getString(),
                List.of(),
                onSave);
        this.stageId = stageId;
        this.count = count;
    }

    @Override
    protected Component subtitle() {
        return count > 1
                ? Component.translatable("editor.historystages.graph.subtitle.many", count)
                : Component.literal(stageId);
    }

    private static String current(String stageId, boolean individual) {
        String text = GraphStageData.get().subtitle(stageId, individual);
        return text == null ? "" : text;
    }
}
