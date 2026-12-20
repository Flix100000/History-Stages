package net.bananemdnsa.historystages.client.editor.group;

import net.bananemdnsa.historystages.client.ClientPacketHandler;
import net.bananemdnsa.historystages.client.editor.graph.StageGraphConfig;
import net.bananemdnsa.historystages.client.editor.widget.ConfirmDialog;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.bananemdnsa.historystages.network.serverbound.AssignStageGroupPacket;
import net.bananemdnsa.historystages.network.serverbound.ReorderStageGroupsPacket;
import net.bananemdnsa.historystages.network.serverbound.SaveStageGroupPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What the group screens and the graph's menus do to stage groups: create, save, delete,
 * reorder, fill. Each change goes to the server and is applied here at once, so the screens do
 * not wait for the sync to show it.
 */
public final class StageGroups {

    /** Colours a new group gets, the first one no group uses yet. */
    private static final String[] PALETTE = {
            "#A0784F", "#D08A3A", "#5F8FC4", "#6FA05A", "#9A6FC4", "#C45F7A", "#4FA0A0", "#C4B05F"};

    private StageGroups() {}

    /** Group ids in the order of their lanes on the map, top first. */
    public static List<String> laneOrder() {
        return StageManager.groupLaneOrder();
    }

    /** A colour for a new group that no other group has yet, where there is one. */
    public static String freshColor() {
        Set<String> used = new HashSet<>();
        for (GraphStageData.Group g : GraphStageData.get().groups().values()) {
            if (g.color != null) used.add(g.color.toUpperCase(Locale.ROOT));
        }
        for (String c : PALETTE) if (!used.contains(c)) return c;
        return PALETTE[GraphStageData.get().groups().size() % PALETTE.length];
    }

    /** The group's band colour as RGB, or -1 when it has none. */
    public static int rgb(GraphStageData.Group group) {
        return group == null || group.color == null ? -1 : ResolvedStyle.parseColor(group.color, -1);
    }

    /** Creates a group with this name and a fresh colour; returns its id. */
    public static String create(String name) {
        GraphStageData.Snapshot data = GraphStageData.get();
        // The server derives the id from the same name and list, so this is the id it stores.
        String id = GraphStageData.newGroupId(name, data.groups().keySet());
        GraphStageData.Group group = new GraphStageData.Group();
        group.name = name;
        group.color = freshColor();
        save(id, group);
        return id;
    }

    public static void save(String id, GraphStageData.Group group) {
        ClientPacketHandler.sendToServer(SaveStageGroupPacket.save(id, group));
        GraphStageData.set(GraphStageData.get().withGroup(id, group));
        StageGraphConfig.invalidateCache();
    }

    /** Puts the stages, by graph key, into the group, or into none with a null id. */
    public static void assign(List<AssignStageGroupPacket.Target> targets, String groupId) {
        if (targets.isEmpty()) return;
        GraphStageData.Snapshot data = GraphStageData.get();
        for (AssignStageGroupPacket.Target t : targets) {
            data = data.withAssignedGroup(t.stageId(), t.individual(), groupId);
        }
        ClientPacketHandler.sendToServer(new AssignStageGroupPacket(targets, groupId == null ? "" : groupId));
        GraphStageData.set(data);
        StageGraphConfig.invalidateCache();
        // The server lays the map out again; doing the same here shows it before the reply.
        net.bananemdnsa.historystages.data.StageManager.recomputeGraphLayout();
    }

    /** Orders the lanes by hand, top first; an empty list gives the order back to the layout. */
    public static void reorder(List<String> ids) {
        ClientPacketHandler.sendToServer(new ReorderStageGroupsPacket(ids));
        GraphStageData.set(GraphStageData.get().withLaneOrder(ids));
        net.bananemdnsa.historystages.data.StageManager.recomputeGraphLayout();
    }

    /** Moves the group one lane up ({@code -1}) or down ({@code +1}). */
    public static void move(String id, int by) {
        List<String> order = new ArrayList<>(laneOrder());
        int i = order.indexOf(id);
        int j = i + by;
        if (i < 0 || j < 0 || j >= order.size()) return;
        order.set(i, order.get(j));
        order.set(j, id);
        reorder(order);
    }

    /** Asks first; then deletes the group and returns to {@code back}, running {@code after}. */
    public static void confirmDelete(Screen back, String id, Runnable after) {
        GraphStageData.Group group = GraphStageData.get().groups().get(id);
        if (group == null) return;
        Minecraft.getInstance().setScreen(new ConfirmDialog(back,
                Component.translatable("editor.historystages.graph.group.delete.title"),
                Component.translatable("editor.historystages.graph.group.delete.confirm", group.name,
                        GraphStageData.get().memberCount(id)),
                () -> {
                    ClientPacketHandler.sendToServer(SaveStageGroupPacket.delete(id));
                    GraphStageData.set(GraphStageData.get().withoutGroup(id));
                    StageGraphConfig.invalidateCache();
                    net.bananemdnsa.historystages.data.StageManager.recomputeGraphLayout();
                    Minecraft.getInstance().setScreen(back);
                    if (after != null) after.run();
                }));
    }
}
