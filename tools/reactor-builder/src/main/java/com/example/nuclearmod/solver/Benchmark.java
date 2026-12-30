package com.example.nuclearmod.solver;

public final class Benchmark {

    private Benchmark() {
    }

    public static void main(String[] args) {
        int failures = 0;
        System.out.println("IAEA-2D reference k_eff = " + IaeaBenchmark.K_2D);
        System.out.println("Harmonic face average (current-conserving), mesh refinement:");
        for (int refine : new int[]{1, 2, 4, 8}) {
            CoreModel model = IaeaBenchmark.model2d(refine);
            long start = System.nanoTime();
            Solution solution = DiffusionSolver.solve(model);
            double ms = (System.nanoTime() - start) / 1e6;
            System.out.printf(java.util.Locale.ROOT,
                    "  refine=%d cells=%d k=%.9f diff=%+.3e outer=%d inner=%d ms=%.1f%n",
                    refine, model.cellCount(), solution.k(),
                    solution.k() - IaeaBenchmark.K_2D,
                    solution.outerSteps(), solution.innerSteps(), ms);
            if (refine == 8 && Math.abs(solution.k() - IaeaBenchmark.K_2D) > 1.0e-4) {
                failures++;
            }
        }

        SolverOptions arithmetic = SolverOptions.FAST
                .withFaceAveraging(FaceAveraging.ARITHMETIC)
                .withTolerances(1.0e-11, 1.0e-11)
                .withMaxOuter(2000);
        Solution py = DiffusionSolver.solve(IaeaBenchmark.model2d(1), arithmetic, null);
        System.out.printf(java.util.Locale.ROOT,
                "Arithmetic face average, 10 cm mesh: k=%.9f "
                        + "(converged Python 1.029582957, diff=%+.3e)%n",
                py.k(), py.k() - 1.029582957);
        if (Math.abs(py.k() - 1.029582957) > 5.0e-9) {
            failures++;
        }

        CoreModel threeD = IaeaBenchmark.model3d(1);
        long start = System.nanoTime();
        Solution s3 = DiffusionSolver.solve(threeD);
        double ms = (System.nanoTime() - start) / 1e6;
        System.out.printf(java.util.Locale.ROOT,
                "IAEA-3D reference k_eff = %.5f; cells=%d k=%.9f diff=%+.3e ms=%.1f%n",
                IaeaBenchmark.K_3D, threeD.cellCount(), s3.k(),
                s3.k() - IaeaBenchmark.K_3D, ms);
        if (Math.abs(s3.k() - IaeaBenchmark.K_3D) > 5.0e-4) {
            failures++;
        }

        Epri9rBenchmark.Result epri9r = Epri9rBenchmark.solve();
        System.out.printf(java.util.Locale.ROOT,
                "EPRI-9R quarter core: k(no ADF)=%.9f k(ADF)=%.9f "
                        + "(VENTURE %.5f, HANS-D %.5f)%n",
                epri9r.noAdfK(), epri9r.adfK(),
                Epri9rBenchmark.REFERENCE_KEFF,
                Epri9rBenchmark.HANS_D_REFERENCE_KEFF);

        LatticeLibrary library = LatticeLibrary.acp100();
        Material uox3 = library.fuel(0.03);
        Material uox49 = library.fuel(0.049);
        double epri3 = 1.325470;
        double epri49 = 1.413992;
        System.out.printf(java.util.Locale.ROOT,
                "SERPENT ACP-100 fuel library: 3%% k_inf=%.6f (EPRI-9 FA-2 %.6f, %+.0f pcm)%n",
                uox3.kInfinity(), epri3,
                (uox3.kInfinity() - epri3) / epri3 * 1.0e5);
        System.out.printf(java.util.Locale.ROOT,
                "  extrapolated 4.9%% k_inf=%.6f (EPRI-9 FA-1 %.6f, %+.0f pcm)%n",
                uox49.kInfinity(), epri49,
                (uox49.kInfinity() - epri49) / epri49 * 1.0e5);

        System.out.println("Game 5x5x5 scoping core (vacuum boundaries):");
        for (double control : new double[]{0.0, 1.0}) {
            CoreModel game = GameCore.build5x5(new double[]{0.04, 0.04, 0.04, 0.04, 0.04},
                    control, 0.0, 0.01, false);
            Solution gs = DiffusionSolver.solve(game);
            System.out.printf(java.util.Locale.ROOT,
                    "  4%% fuel, control insertion %.0f: k=%.9f%n", control, gs.k());
        }

        FuelMaterialModel fuelModel = new FuelMaterialModel(library, 0.04);
        System.out.println("Variable U-235 enrichment (U-235 mass fraction of uranium):");
        double previousK = Double.NaN;
        for (double enrichment : new double[]{0.03, 0.04, 0.05}) {
            FuelComposition composition = FuelComposition.fromU235MassFraction(enrichment);
            Material fuel = fuelModel.materialFor(enrichment);
            CoreModel game = GameCore.build5x5(
                    new double[]{enrichment, enrichment, enrichment, enrichment, enrichment},
                    0.0, 0.0, 0.01, false);
            Solution solution = DiffusionSolver.solve(game);
            System.out.printf(java.util.Locale.ROOT,
                    "  %.0f%% U-235: atom fraction=%.6f sa2=%.6f nsf2=%.6f k=%.9f%n",
                    enrichment * 100.0, composition.u235AtomFraction(),
                    fuel.sa2(), fuel.nsf2(), solution.k());
            if (Double.isFinite(previousK) && !(solution.k() > previousK)) {
                failures++;
            }
            previousK = solution.k();
        }
        if (Math.abs(fuelModel.materialFor(0.04).sa2()
                - library.fuel(0.04).sa2()) > 1.0e-12) {
            failures++;
        }
        Material[] builderPalette = library.builderPalette();
        System.out.printf(java.util.Locale.ROOT,
                "  builder palette k_inf: strong=%.6f normal=%.6f rodded=%.6f%n",
                builderPalette[0].kInfinity(),
                builderPalette[1].kInfinity(),
                builderPalette[2].kInfinity());
        if (!(builderPalette[0].kInfinity() > builderPalette[1].kInfinity())
                || !(builderPalette[2].kInfinity() < 1.0)) {
            failures++;
        }
        if (!(builderPalette[2].sa1() > builderPalette[1].sa1())
                || !(builderPalette[4].sa1() > builderPalette[3].sa1())) {
            failures++;
        }

        double[][][] mixed = new double[5][5][5];
        for (int k = 0; k < 5; k++) {
            for (int j = 0; j < 5; j++) {
                for (int i = 0; i < 5; i++) {
                    mixed[k][j][i] = 0.04;
                }
            }
        }
        mixed[0][0][0] = 0.05;
        CoreModel mixedCore = GameCore.build5x5(mixed, 0.0, 0.0, 0.01, false);
        Solution mixedSolution = DiffusionSolver.solve(mixedCore);
        System.out.printf(java.util.Locale.ROOT,
                "  mixed per-cell enrichment (one 5%% fuel block, rest 4%%): k=%.9f%n",
                mixedSolution.k());

        Material adfFuel = library.fuel(0.04)
                .withDiscontinuityFactors(DiscontinuityFactors.uniform(1.023, 1.051));
        Material[][][] adfMaterials = new Material[5][5][5];
        for (int k = 0; k < 5; k++) {
            for (int j = 0; j < 5; j++) {
                for (int i = 0; i < 5; i++) {
                    adfMaterials[k][j][i] = adfFuel;
                }
            }
        }
        CoreModel adfCore = GameCore.build5x5FromFuelMaterials(
                adfMaterials, 0.0, 0.0, 0.01, false);
        Solution adfSolution = DiffusionSolver.solve(adfCore);
        double baseGameK = DiffusionSolver.solve(GameCore.build5x5(
                new double[]{0.04, 0.04, 0.04, 0.04, 0.04},
                0.0, 0.0, 0.01, false)).k();
        System.out.printf(java.util.Locale.ROOT,
                "  ADF nonsymmetric solver check (EPRI-9 baffle-side DF 1.023/1.051): base k=%.9f ADF k=%.9f%n",
                baseGameK, adfSolution.k());
        if (!Double.isFinite(adfSolution.k())
                || Math.abs(adfSolution.k() - baseGameK) < 1.0e-9) {
            failures++;
        }

        Material coreFuel = library.fuel(0.04);
        Material coreWater = library.radialWater();
        Material[] corePalette = {
                coreFuel, coreWater,
                library.topWater(), library.bottomWater(),
                library.topZircaloy(), library.bottomZircaloy()
        };
        int[] coreRows = {3, 5, 7, 9, 9, 9, 7, 5, 3};
        double corePitch = 21.504;
        CoreModel acpCore = new CoreModel(11, 11, 53, corePitch, 5.0, corePalette);
        acpCore.fill(1);
        for (int k = 0; k < 53; k++) {
            int reflectorMaterial;
            if (k < 4) {
                reflectorMaterial = 2;
            } else if (k == 4) {
                reflectorMaterial = 4;
            } else if (k == 48) {
                reflectorMaterial = 5;
            } else if (k >= 49) {
                reflectorMaterial = 3;
            } else {
                reflectorMaterial = 1;
            }
            for (int j = 0; j < 11; j++) {
                for (int i = 0; i < 11; i++) {
                    acpCore.set(i, j, k, reflectorMaterial);
                }
            }
        }
        for (int j = 0; j < 9; j++) {
            int width = coreRows[j];
            int startX = (9 - width) / 2;
            for (int i = 0; i < width; i++) {
                for (int k = 5; k <= 47; k++) {
                    acpCore.set(startX + i + 1, j + 1, k, 0);
                }
            }
        }
        acpCore.allEdges(0.0);
        Solution acpCoreSolution = DiffusionSolver.solve(acpCore);
        double acpReference = library.referenceKEffective(0.04);
        System.out.printf(java.util.Locale.ROOT,
                "  57-FA ACP-100 reconstruction: k=%.9f SERPENT ref=%.5f diff=%+.0f pcm%n",
                acpCoreSolution.k(), acpReference,
                (acpCoreSolution.k() - acpReference) / acpReference * 1.0e5);
        if (!Double.isFinite(acpCoreSolution.k()) || acpCoreSolution.k() <= 0.0) {
            failures++;
        }

        FuelChain.State fuelInitial = FuelChain.initial(0.04);
        double fuelFlux = FuelChain.solveFlux(42.0, 3.0, 0.04);
        FuelChain.State fuelState = FuelChain.integrate(fuelFlux, 3.0, 180, 0.04);
        double fuelTotalEnergy = fuelState.energyJoules();
        double u235Remaining = fuelState.atom("U235") / fuelInitial.atom("U235");
        double puMass = FuelChain.totalPlutoniumMassGrams(fuelState);
        double puFractionOfInitial = puMass / 10.0;
        double puFissionShare = fuelState.energyJoulesByGroup(1) / fuelTotalEnergy;
        double u236FractionOfUranium = FuelChain.speciesMassGrams(fuelState, "U236")
                / FuelChain.initialUraniumMassGrams(0.04);
        double minorActinideFraction = FuelChain.minorActinideMassGrams(fuelState) / 10.0;
        System.out.println("PWR-UE fuel chain, 4% UO2, 42 GWd/tU over 3 years:");
        System.out.printf(java.util.Locale.ROOT,
                "  flux=%.4e energy=%.4f GJ burnup=%.4f GWd/tU%n",
                fuelFlux, fuelTotalEnergy / 1.0e9, fuelState.burnupGwdPerT(0.04));
        System.out.printf(java.util.Locale.ROOT,
                "  U-235 remaining=%.2f%% Pu=%.3f%% Pu fission share=%.3f%%%n",
                u235Remaining * 100.0, puFractionOfInitial * 100.0, puFissionShare * 100.0);
        System.out.printf(java.util.Locale.ROOT,
                "  U-236/U=%.3f%% minor actinides=%.3f%%%n",
                u236FractionOfUranium * 100.0, minorActinideFraction * 100.0);
        double pu236Mass = FuelChain.speciesMassGrams(fuelState, "Pu236");
        double pu237Mass = FuelChain.speciesMassGrams(fuelState, "Pu237");
        double u232Mass = FuelChain.speciesMassGrams(fuelState, "U232");
        System.out.printf(java.util.Locale.ROOT,
                "  Pu-236=%.3e g Pu-237=%.3e g U-232=%.3e g%n",
                pu236Mass, pu237Mass, u232Mass);
        if (!(pu236Mass > 0.0) || !(pu237Mass > 0.0) || !(u232Mass > 0.0)) {
            failures++;
        }
        if (Math.abs(u235Remaining * 100.0 - 19.81) > 0.05
                || Math.abs(puFractionOfInitial * 100.0 - 1.051) > 0.01
                || Math.abs(puFissionShare * 100.0 - 36.007) > 0.1
                || Math.abs(u236FractionOfUranium * 100.0 - 0.513) > 0.01
                || Math.abs(minorActinideFraction * 100.0 - 0.093) > 0.01) {
            failures++;
        }

        Material burned = fuelModel.materialForBurnup(0.04, fuelInitial, fuelState);
        System.out.printf(java.util.Locale.ROOT,
                "  burnup thermal material: sa2=%.6f nsf2=%.6f sf2=%.6f%n",
                burned.sa2(), burned.nsf2(), burned.sf2());
        if (!(burned.sa2() < fuelModel.materialFor(0.04).sa2())) {
            failures++;
        }

        XenonPoison.Equilibrium xenon = XenonPoison.equilibrium(2.825e13, 0.135 / 2.43);
        System.out.printf(java.util.Locale.ROOT,
                "  equilibrium Xe-135: n=%.4e cm^-3 sigmaXe=%.6f cm^-1%n",
                xenon.xenonNumberDensity(), xenon.sigmaXe());
        if (Math.abs(xenon.xenonNumberDensity() - 1.078e15) > 0.01e15
                || Math.abs(xenon.sigmaXe() - 2.857e-3) > 2.0e-5) {
            failures++;
        }

        PointKinetics.State kineticEquilibrium = PointKinetics.steadyState(1.0);
        PointKinetics.State kineticIdle = PointKinetics.advance(kineticEquilibrium, 0.0, 1000.0);
        PointKinetics.State kineticPositive = PointKinetics.advance(kineticEquilibrium, 0.0005, 1.0);
        PointKinetics.State kineticNegative = PointKinetics.advance(kineticEquilibrium, -0.0005, 1.0);
        System.out.printf(java.util.Locale.ROOT,
                "  six-group point kinetics: idle=%.6f +0.0005=%.6f -0.0005=%.6f%n",
                kineticIdle.neutronPopulation(), kineticPositive.neutronPopulation(),
                kineticNegative.neutronPopulation());
        if (Math.abs(kineticIdle.neutronPopulation() - 1.0) > 1.0e-9
                || !(kineticPositive.neutronPopulation() > 1.0)
                || !(kineticNegative.neutronPopulation() < 1.0)) {
            failures++;
        }

        double fuelMassPerBlock = ThermalHydraulics.fuelUraniumMassKgPerBlock();
        double referenceFuelMass = 1096.0 * fuelMassPerBlock;
        double referencePower = ThermalHydraulics.designPowerForCycle(
                referenceFuelMass, 42.0, 3.0);
        double referenceFlow = referencePower
                / (ThermalHydraulics.CP_WATER * 30.0);
        System.out.printf(java.util.Locale.ROOT,
                "  thermal reference: fuel=%.2f tU P=%.3f GWth flow=%.1f kg/s%n",
                referenceFuelMass / 1000.0, referencePower / 1.0e9, referenceFlow);
        if (Math.abs(referenceFuelMass / 1000.0 - 27.95) > 0.01
                || Math.abs(referencePower / 1.0e9 - 1.071) > 0.005
                || Math.abs(referenceFlow - 8543.0) > 5.0) {
            failures++;
        }

        double[][][] coupledEnrichment = new double[5][5][5];
        for (int k = 0; k < 5; k++) {
            for (int j = 0; j < 5; j++) {
                for (int i = 0; i < 5; i++) {
                    coupledEnrichment[k][j][i] = 0.04;
                }
            }
        }
        CoupledCore coupled = new CoupledCore(coupledEnrichment, 0.0, 0.0, 0.01, false);
        coupled.initializeXenonEquilibrium(1.0e6);
        Solution coupledSolution = coupled.solve(1.0e6, 100.0, 20.0);
        FuelChain.State coupledBefore = coupled.fuelState(2, 2, 0);
        coupled.advanceFuel(1.0e6, 30.0 * 86400.0, 1);
        coupled.advanceXenon(1.0e6, 30.0 * 86400.0);
        FuelChain.State coupledAfter = coupled.fuelState(2, 2, 0);
        double coupledBurnup = coupledAfter.burnupGwdPerT(0.04);
        System.out.printf(java.util.Locale.ROOT,
                "  coupled 5x5: k with equilibrium Xe=%.9f burnup after 30 d=%.5f GWd/tU%n",
                coupledSolution.k(), coupledBurnup);
        if (!(coupledBurnup > 0.0)
                || !(coupledAfter.atom("U235") < coupledBefore.atom("U235"))) {
            failures++;
        }
        CoupledReactor coupledReactor = new CoupledReactor(coupled, 1.0e6, 100.0, 20.0,
                ReactivityFeedback.representativePwr(20.0, 20.0));
        CoupledReactor.StepResult coupledStep = coupledReactor.step(0.0, 1.0, 1);
        System.out.printf(java.util.Locale.ROOT,
                "  coupled dynamics: total rho=%.6f power=%.4f MW%n",
                coupledStep.totalReactivity(), coupledStep.powerWatts() / 1.0e6);
        if (!(coupledStep.totalReactivity() < 0.0)
                || !(coupledStep.powerWatts() < 1.0e6)) {
            failures++;
        }

        if (failures != 0) {
            System.err.println(failures + " validation check(s) failed");
            System.exit(1);
        }
        System.out.println("All validation checks passed.");
    }
}
