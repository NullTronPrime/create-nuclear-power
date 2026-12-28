package com.example.nuclearmod.solver;

public record ReactivityFeedback(
        double fuelTemperaturePcmPerK,
        double moderatorTemperaturePcmPerK,
        double voidPcmPerVoidFraction,
        double referenceFuelTemperatureC,
        double referenceModeratorTemperatureC) {

    public double reactivity(double fuelTemperatureC,
                             double moderatorTemperatureC,
                             double voidFraction) {
        double fuel = fuelTemperaturePcmPerK * (fuelTemperatureC - referenceFuelTemperatureC);
        double moderator = moderatorTemperaturePcmPerK
                * (moderatorTemperatureC - referenceModeratorTemperatureC);
        double voidTerm = voidPcmPerVoidFraction * voidFraction;
        return (fuel + moderator + voidTerm) * 1.0e-5;
    }

    public static ReactivityFeedback representativePwr(double referenceFuelTemperatureC,
                                                       double referenceModeratorTemperatureC) {
        return new ReactivityFeedback(-2.5, -25.0, 0.0,
                referenceFuelTemperatureC, referenceModeratorTemperatureC);
    }

    public static ReactivityFeedback representativeBwr(double referenceFuelTemperatureC,
                                                       double referenceModeratorTemperatureC) {
        return new ReactivityFeedback(-2.5, -10.0, -15000.0,
                referenceFuelTemperatureC, referenceModeratorTemperatureC);
    }
}
