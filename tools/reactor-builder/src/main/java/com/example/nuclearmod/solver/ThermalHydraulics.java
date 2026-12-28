package com.example.nuclearmod.solver;

import java.util.ArrayList;
import java.util.List;

public final class ThermalHydraulics {

    public static final int RODS_PER_BLOCK = 264;
    public static final double ROD_LENGTH_M = 0.20;
    public static final double ROD_RADIUS_M = 0.4095e-2;
    public static final double RHO_UO2_KG_PER_M3 = 10400.0;
    public static final double K_FUEL = 3.0;
    public static final double K_CLAD = 16.0;
    public static final double H_GAP = 6000.0;
    public static final double H_FILM = 30000.0;
    public static final double R_GAP_M = 0.414e-2;
    public static final double R_CLAD_OUT_M = 0.475e-2;
    public static final double CP_WATER = 4180.0;
    public static final double H_FG = 2.257e6;
    public static final double RHO_LIQUID = 958.0;
    public static final double RHO_GAS = 0.598;
    public static final double T_IN_C = 20.0;
    public static final double T_SAT_C = 100.0;
    public static final double SATURATED_LIQUID_ENTHALPY_KJ_PER_KG = 419.0;

    private ThermalHydraulics() {
    }

    public static double fuelUO2MassKgPerBlock() {
        return RODS_PER_BLOCK * Math.PI * ROD_RADIUS_M * ROD_RADIUS_M
                * ROD_LENGTH_M * RHO_UO2_KG_PER_M3;
    }

    public static double fuelUraniumMassKgPerBlock() {
        return fuelUO2MassKgPerBlock() * FuelChain.M_U / FuelChain.M_UO2;
    }

    public static double designPowerForCycle(double fuelUraniumMassKg,
                                             double burnupGwdPerT,
                                             double years) {
        return (fuelUraniumMassKg / 1000.0) * burnupGwdPerT * 1.0e9
                * 86400.0 / (years * 365.25 * 86400.0);
    }

    public static PinTemperatures pinTemperatures(double linearHeatRateWPerM,
                                                  double coolantTemperatureC) {
        double fuelRise = linearHeatRateWPerM / (4.0 * Math.PI * K_FUEL);
        double gapRise = linearHeatRateWPerM / (2.0 * Math.PI * R_GAP_M * H_GAP);
        double cladRise = linearHeatRateWPerM
                * Math.log(R_CLAD_OUT_M / ROD_RADIUS_M) / (2.0 * Math.PI * K_CLAD);
        double filmRise = linearHeatRateWPerM
                / (2.0 * Math.PI * R_CLAD_OUT_M * H_FILM);
        double center = coolantTemperatureC + fuelRise + gapRise + cladRise + filmRise;
        double average = coolantTemperatureC + 0.5 * fuelRise + gapRise + cladRise + filmRise;
        double cladOuter = coolantTemperatureC + filmRise;
        return new PinTemperatures(center, average, cladOuter);
    }

    public static Result steadyState(Solution solution, double totalPowerWatts,
                                     double coolantFlowKgPerS, double inletTemperatureC) {
        CoreModel model = solution.model();
        int rx = (int) Math.round(20.0 / model.cellSize());
        int ry = rx;
        int rz = (int) Math.round(20.0 / model.cellHeight());
        if (rx < 1 || rz < 1 || Math.abs(rx * model.cellSize() - 20.0) > 1.0e-9
                || Math.abs(rz * model.cellHeight() - 20.0) > 1.0e-9) {
            throw new IllegalArgumentException("Thermal model requires 20 cm blocks");
        }
        int nbx = model.nx() / rx;
        int nby = model.ny() / ry;
        int nbz = model.nz() / rz;
        if (nbx * rx != model.nx() || nby * ry != model.ny() || nbz * rz != model.nz()) {
            throw new IllegalArgumentException("Grid dimensions are not whole 20 cm blocks");
        }

        boolean[][][] fuel = new boolean[nbx][nby][nbz];
        double[][][] blockPower = new double[nbx][nby][nbz];
        double scale = solution.scaleForPower(totalPowerWatts);
        double cellPowerFactor = scale * model.cellVolume() * Solution.ENERGY_PER_FISSION;
        for (int z = 0; z < model.nz(); z++) {
            for (int y = 0; y < model.ny(); y++) {
                for (int x = 0; x < model.nx(); x++) {
                    Material material = model.material(x, y, z);
                    if (material == null || !material.isFissile()) {
                        continue;
                    }
                    int bx = x / rx;
                    int by = y / ry;
                    int bz = z / rz;
                    fuel[bx][by][bz] = true;
                    blockPower[bx][by][bz] += solution.fissionRate(x, y, z) * cellPowerFactor;
                }
            }
        }

        int fuelColumnCount = 0;
        for (int bx = 0; bx < nbx; bx++) {
            for (int by = 0; by < nby; by++) {
                for (int bz = 0; bz < nbz; bz++) {
                    if (fuel[bx][by][bz]) {
                        fuelColumnCount++;
                        break;
                    }
                }
            }
        }
        if (fuelColumnCount == 0) {
            throw new IllegalArgumentException("No fuel columns in the thermal model");
        }
        double flowPerColumn = coolantFlowKgPerS / fuelColumnCount;
        List<BlockResult> blocks = new ArrayList<>();
        double maxCenter = Double.NEGATIVE_INFINITY;
        double maxAverage = Double.NEGATIVE_INFINITY;
        double maxQuality = 0.0;
        double outletSum = 0.0;
        double fuelAverageSum = 0.0;
        double cladAverageSum = 0.0;
        double qualitySum = 0.0;
        double voidFractionSum = 0.0;
        int fuelBlockCount = 0;

        for (int bx = 0; bx < nbx; bx++) {
            for (int by = 0; by < nby; by++) {
                boolean hasFuel = false;
                for (int bz = 0; bz < nbz; bz++) {
                    if (fuel[bx][by][bz]) {
                        hasFuel = true;
                        break;
                    }
                }
                if (!hasFuel) {
                    continue;
                }
                double enthalpy = CP_WATER * inletTemperatureC / 1000.0;
                double previousOutlet = inletTemperatureC;
                for (int bz = 0; bz < nbz; bz++) {
                    double powerWatts = blockPower[bx][by][bz];
                    enthalpy += (powerWatts / 1000.0) / flowPerColumn;
                    double outlet;
                    double quality;
                    if (enthalpy <= SATURATED_LIQUID_ENTHALPY_KJ_PER_KG) {
                        outlet = enthalpy * 1000.0 / CP_WATER;
                        quality = 0.0;
                    } else {
                        outlet = T_SAT_C;
                        quality = Math.min(1.0,
                                (enthalpy - SATURATED_LIQUID_ENTHALPY_KJ_PER_KG)
                                        / (H_FG / 1000.0));
                    }
                    double blockCoolant = 0.5 * (previousOutlet + outlet);
                    if (fuel[bx][by][bz]) {
                        double qPrime = powerWatts / (RODS_PER_BLOCK * ROD_LENGTH_M);
                        PinTemperatures temps = pinTemperatures(qPrime, blockCoolant);
                        blocks.add(new BlockResult(bx, by, bz, powerWatts,
                                temps.fuelCenterC(), temps.fuelAverageC(),
                                temps.cladOuterC(), outlet, quality));
                        maxCenter = Math.max(maxCenter, temps.fuelCenterC());
                        maxAverage = Math.max(maxAverage, temps.fuelAverageC());
                        maxQuality = Math.max(maxQuality, quality);
                        outletSum += outlet;
                        fuelAverageSum += temps.fuelAverageC();
                        cladAverageSum += temps.cladOuterC();
                        qualitySum += quality;
                        voidFractionSum += quality > 0.0
                                ? 1.0 / (1.0 + (RHO_GAS / RHO_LIQUID) * (1.0 - quality) / quality)
                                : 0.0;
                        fuelBlockCount++;
                    }
                    previousOutlet = outlet;
                }
            }
        }
        double averageOutlet = outletSum / fuelBlockCount;
        return new Result(inletTemperatureC, coolantFlowKgPerS, fuelColumnCount,
                flowPerColumn, maxCenter, maxAverage,
                fuelAverageSum / fuelBlockCount, cladAverageSum / fuelBlockCount,
                averageOutlet, maxQuality, qualitySum / fuelBlockCount,
                voidFractionSum / fuelBlockCount, blocks);
    }

    public record PinTemperatures(double fuelCenterC, double fuelAverageC, double cladOuterC) {
    }

    public record BlockResult(int x, int y, int z, double powerWatts,
                              double fuelCenterC, double fuelAverageC,
                              double cladOuterC, double coolantOutletC, double quality) {
    }

    public record Result(double inletTemperatureC, double coolantFlowKgPerS,
                         int fuelColumnCount, double massFlowPerFuelColumnKgPerS,
                         double maxFuelCenterC, double maxFuelAverageC,
                         double averageFuelTemperatureC, double averageCladTemperatureC,
                         double averageCoolantOutletC, double maxQuality,
                         double averageQuality, double averageVoidFraction,
                         List<BlockResult> blocks) {
    }
}
