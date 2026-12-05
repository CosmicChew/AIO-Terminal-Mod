package com.cosmicchew.terminalmod.material;

import java.util.List;

/**
 * Central enum for gems, carbon materials, fabrics, fibers, plastics, and polymers.
 */
public enum GemType {
    // Gems & Carbon
    RAW_GRAPHITE("raw_graphite", "Raw Graphite", Category.GEM_CARBON, List.of("raw_materials/graphite", "raw_materials")),
    GRAPHITE_DUST("graphite_dust", "Graphite Dust", Category.GEM_CARBON, List.of("dusts/graphite", "dusts")),
    SILICON_DUST("silicon_dust", "Silicon Dust", Category.GEM_CARBON, List.of("dusts/silicon", "dusts")),
    SILICON_BOULE("silicon_boule", "Silicon Boule", Category.GEM_CARBON, List.of("silicon")),
    SILICON_WAFER("silicon_wafer", "Silicon Wafer", Category.GEM_CARBON, List.of("wafers/silicon", "silicon")),
    RUBY("ruby", "Ruby", Category.GEM_CARBON, List.of("gems/ruby", "gems")),
    SAPPHIRE("sapphire", "Sapphire", Category.GEM_CARBON, List.of("gems/sapphire", "gems")),
    INDUSTRIAL_DIAMOND("industrial_diamond", "Industrial Diamond", Category.GEM_CARBON, List.of("gems/industrial_diamond", "gems")),
    CARBON_FIBER_THREAD("carbon_fiber_thread", "Carbon Fiber Thread", Category.GEM_CARBON, List.of("fibers/carbon", "fibers")),
    CARBON_MESH("carbon_mesh", "Carbon Mesh", Category.GEM_CARBON, List.of("meshes/carbon")),
    CARBON_PLATE("carbon_plate", "Carbon Plate", Category.GEM_CARBON, List.of("plates/carbon", "plates")),

    // Fabrics & Fibers
    RAW_SILK("raw_silk", "Raw Silk", Category.FABRIC_FIBER, List.of("fibers/silk", "fibers")),
    SILK_THREAD("silk_thread", "Silk Thread", Category.FABRIC_FIBER, List.of("strings/silk", "strings")),
    SILK_FABRIC("silk_fabric", "Silk Fabric", Category.FABRIC_FIBER, List.of("fabrics/silk", "fabrics")),
    ARAMID_FIBER("aramid_fiber", "Aramid Fiber", Category.FABRIC_FIBER, List.of("fibers/aramid", "fibers")),
    ARAMID_WEAVE("aramid_weave", "Aramid Weave (Kevlar)", Category.FABRIC_FIBER, List.of("fabrics/aramid", "fabrics/kevlar", "fabrics")),
    FIBERGLASS_THREAD("fiberglass_thread", "Fiberglass Thread", Category.FABRIC_FIBER, List.of("fibers/fiberglass", "fibers")),
    FIBERGLASS_SHEET("fiberglass_sheet", "Fiberglass Sheet", Category.FABRIC_FIBER, List.of("sheets/fiberglass", "plates/fiberglass", "plates")),

    // Plastics & Polymers
    POLYETHYLENE_PELLET("polyethylene_pellet", "Polyethylene Pellet", Category.PLASTIC_POLYMER, List.of("pellets/polyethylene", "plastics")),
    POLYETHYLENE_SHEET("polyethylene_sheet", "Polyethylene Sheet", Category.PLASTIC_POLYMER, List.of("sheets/polyethylene", "plates/polyethylene", "plastics")),
    POLYCARBONATE_PLATE("polycarbonate_plate", "Polycarbonate Plate", Category.PLASTIC_POLYMER, List.of("plates/polycarbonate", "plates", "plastics")),
    RUBBER_SHEET("rubber_sheet", "Rubber Sheet", Category.PLASTIC_POLYMER, List.of("sheets/rubber", "plates/rubber", "rubbers"));

    public enum Category {
        GEM_CARBON,
        FABRIC_FIBER,
        PLASTIC_POLYMER
    }

    private final String id;
    private final String displayName;
    private final Category category;
    private final List<String> commonTagPaths;

    GemType(String id, String displayName, Category category, List<String> commonTagPaths) {
        this.id = id;
        this.displayName = displayName;
        this.category = category;
        this.commonTagPaths = commonTagPaths;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Category getCategory() {
        return category;
    }

    public List<String> getCommonTagPaths() {
        return commonTagPaths;
    }
}
