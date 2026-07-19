package com.rubberband75.stonewakerrelics.reaction;

import java.util.Locale;
import org.bukkit.Material;

public enum ToolCategory {
    PICKAXE,
    AXE,
    SHOVEL,
    HOE,
    SHEARS;

    public boolean matches(Material material) {
        String name = material.name().toUpperCase(Locale.ROOT);
        return switch (this) {
            case PICKAXE -> name.endsWith("_PICKAXE");
            // "_AXE" would also match pickaxes, so exclude them explicitly.
            case AXE -> name.endsWith("_AXE") && !name.endsWith("_PICKAXE");
            case SHOVEL -> name.endsWith("_SHOVEL");
            case HOE -> name.endsWith("_HOE");
            case SHEARS -> material == Material.SHEARS;
        };
    }
}
