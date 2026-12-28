package net.bananemdnsa.historystages.client.editor.graph;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/** Text a pack author typed into the graph files: a translation key if one exists, else literal with {@code &} codes. */
public final class GraphText {

    private GraphText() {}

    public static Component packText(String raw) {
        return I18n.exists(raw) ? Component.translatable(raw) : Component.literal(raw.replace('&', '§'));
    }
}
