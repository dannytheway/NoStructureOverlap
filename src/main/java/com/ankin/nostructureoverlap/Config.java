package com.ankin.nostructureoverlap;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Mod.EventBusSubscriber(modid = Nostructureoverlap.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Config {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.BooleanValue ENABLE_OVERLAP_PREVENTION = BUILDER
            .comment("Enable structure overlap prevention using StructureStart bounding boxes.")
            .define("enableOverlapPrevention", true);

    private static final ForgeConfigSpec.BooleanValue LOG_BLOCKED_STRUCTURES = BUILDER
            .comment("Log when structures are blocked due to bounding-box overlap with a different structure id.")
            .define("logBlockedStructures", true);

    private static final ForgeConfigSpec.BooleanValue USE_3D_OVERLAP_DETECTION = BUILDER
            .comment(
                    "Use full 3D BoundingBox.intersects (default).",
                    "When false, only X/Z overlap is considered so vertically separated structures may coexist."
            )
            .define("use3DOverlapDetection", true);

    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> STRUCTURE_WHITELIST = BUILDER
            .comment(
                    "If non-empty, only these structure registry ids or tags participate in overlap checks.",
                    "Examples: [\"minecraft:village_plains\", \"#minecraft:village\"]"
            )
            .define("structureWhitelist", Arrays.asList(), Config::isValidStructureIdList);

    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> STRUCTURE_BLACKLIST = BUILDER
            .comment(
                    "Structure registry ids or tags excluded from overlap checks (always allowed to place).",
                    "Examples: [\"minecraft:ruined_portal\", \"#minecraft:village\"]"
            )
            .define("structureBlacklist", Arrays.asList(), Config::isValidStructureIdList);

    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> STRUCTURE_SPECIFIC_ENABLED_RAW = BUILDER
            .comment(
                    "Per-structure participation overrides. Format: [\"structure_id=true\", \"another_id=false\"]",
                    "Example: [\"minecraft:village_plains=true\", \"minecraft:mineshaft=false\"]"
            )
            .define("structureSpecificEnabled", Arrays.asList(), Config::isValidStructureBooleanList);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    public static boolean enableOverlapPrevention;
    public static boolean logBlockedStructures;
    public static boolean use3DOverlapDetection;
    public static Set<String> structureWhitelist;
    public static Set<String> structureBlacklist;
    public static Map<String, Boolean> structureSpecificEnabled;

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event) {
        enableOverlapPrevention = ENABLE_OVERLAP_PREVENTION.get();
        logBlockedStructures = LOG_BLOCKED_STRUCTURES.get();
        use3DOverlapDetection = USE_3D_OVERLAP_DETECTION.get();
        structureWhitelist = new HashSet<>(STRUCTURE_WHITELIST.get());
        structureBlacklist = new HashSet<>(STRUCTURE_BLACKLIST.get());

        structureSpecificEnabled = new LinkedHashMap<>();
        for (String entry : STRUCTURE_SPECIFIC_ENABLED_RAW.get()) {
            String[] parts = entry.split("=", 2);
            if (parts.length == 2) {
                structureSpecificEnabled.put(parts[0], Boolean.parseBoolean(parts[1]));
            }
        }
    }

    private static boolean isValidStructureId(Object obj) {
        if (!(obj instanceof String str)) {
            return false;
        }
        String location = str.startsWith("#") ? str.substring(1) : str;
        return location.contains(":") && ResourceLocation.tryParse(location) != null;
    }

    private static boolean isValidStructureIdList(Object obj) {
        if (!(obj instanceof List<?> list)) {
            return false;
        }
        for (Object item : list) {
            if (!isValidStructureId(item)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isValidStructureBooleanList(Object obj) {
        if (!(obj instanceof List<?> list)) {
            return false;
        }
        for (Object item : list) {
            if (!(item instanceof String str)) {
                return false;
            }
            if (!str.contains("=")) {
                return false;
            }
            String[] parts = str.split("=", 2);
            if (parts.length != 2) {
                return false;
            }
            if (!isValidStructureId(parts[0])) {
                return false;
            }
            if (!parts[1].equals("true") && !parts[1].equals("false")) {
                return false;
            }
        }
        return true;
    }

    public static boolean isStructureEnabled(String structureId, Set<String> structureTags) {
        if (structureSpecificEnabled.containsKey(structureId)) {
            return structureSpecificEnabled.get(structureId);
        }
        if (matches(structureBlacklist, structureId, structureTags)) {
            return false;
        }
        if (!structureWhitelist.isEmpty()) {
            return matches(structureWhitelist, structureId, structureTags);
        }
        return true;
    }

    private static boolean matches(Set<String> selectors, String structureId, Set<String> structureTags) {
        return selectors.contains(structureId)
                || structureTags.stream().anyMatch(tag -> selectors.contains("#" + tag));
    }
}
