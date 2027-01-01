package com.example.nuclearmod.solver;

public record Block(Kind kind, double enrichment) {
    public enum Kind {
        FUEL(true), CONTROL_ROD(true), WATER(true), GRAPHITE(false), REFLECTOR(false), CASING(false);

        final boolean flows;

        Kind(boolean flows) {
            this.flows = flows;
        }
    }

    public static final Block CONTROL_ROD = new Block(Kind.CONTROL_ROD, 0);
    public static final Block WATER = new Block(Kind.WATER, 0);
    public static final Block GRAPHITE = new Block(Kind.GRAPHITE, 0);
    public static final Block REFLECTOR = new Block(Kind.REFLECTOR, 0);
    public static final Block CASING = new Block(Kind.CASING, 0);

    public static Block fuel(double enrichment) {
        return new Block(Kind.FUEL, enrichment);
    }

    public boolean isFuel() {
        return kind == Kind.FUEL;
    }

    CrossSections data() {
        return switch (kind) {
            case FUEL -> BlockFuel.of(enrichment);
            case CONTROL_ROD -> SolidBlocks.controlRod();
            case WATER -> SolidBlocks.water();
            case GRAPHITE -> SolidBlocks.graphite();
            case REFLECTOR -> SolidBlocks.beryllium();
            case CASING -> SolidBlocks.casing();
        };
    }
}
