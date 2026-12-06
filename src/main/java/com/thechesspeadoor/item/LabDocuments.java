package com.thechesspeadoor.item;

import com.thechesspeadoor.registry.ModComponents;
import com.thechesspeadoor.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The lab documents (ARCHITECTURE.md section 14). Each is a {@code lab_document} item with the
 * {@code thechesspeadoor:lab_document} id component, a translated name, lore and a written-book body whose pages
 * are translatable ({@code document.thechesspeadoor.<id>.page<N>}), so they read in the player's language.
 */
public final class LabDocuments {
    /** id -> number of pages. */
    public static final Map<String, Integer> PAGES = new LinkedHashMap<>();

    public static final String RECEPTION_MEMO = add("reception_memo", 2);
    public static final String PERSONNEL_NOTICE = add("personnel_notice", 1);
    public static final String PROJECT_HISTORY = add("project_history", 3);
    public static final String PROTOCOL_F92 = add("protocol_f92", 2);
    public static final String SUBJECT_DOSSIER = add("subject_dossier", 2);
    public static final String DOCTOR_LOG = add("doctor_log", 3);
    public static final String INCIDENT_REPORT = add("incident_report", 3);
    public static final String KNIGHT_NOTE = add("knight_note", 2);
    public static final String ARCHIVE_NOTE = add("archive_note", 1);
    public static final String TECHNICIAN_NOTE = add("technician_note", 2);
    public static final String VOLUNTEER_LETTER = add("volunteer_letter", 2);
    // v3: the Chess Infection (ARCHITECTURE.md section 24)
    public static final String INFECTION_REPORT = add("infection_report", 3);
    public static final String MINER_DIARY = add("miner_diary", 2);

    private LabDocuments() {}

    private static String add(String id, int pages) {
        PAGES.put(id, pages);
        return id;
    }

    public static ItemStack create(String id) {
        ItemStack stack = new ItemStack(ModItems.LAB_DOCUMENT);
        apply(stack, id);
        return stack;
    }

    /** Writes the components of document {@code id} onto {@code stack}. */
    public static void apply(ItemStack stack, String id) {
        int pages = PAGES.getOrDefault(id, 1);
        String base = "document.thechesspeadoor." + id;
        stack.set(ModComponents.LAB_DOCUMENT, id);
        stack.set(DataComponents.ITEM_NAME, Component.translatable(base + ".title"));
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                Component.translatable(base + ".lore").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC))));
        List<Filterable<Component>> list = new ArrayList<>(pages);
        for (int i = 1; i <= pages; i++) {
            list.add(Filterable.passThrough(Component.translatable(base + ".page" + i)));
        }
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(id), "F-92", 0, list, true));
    }

    public static List<ItemStack> all() {
        List<ItemStack> out = new ArrayList<>();
        for (String id : PAGES.keySet()) out.add(create(id));
        return out;
    }
}
