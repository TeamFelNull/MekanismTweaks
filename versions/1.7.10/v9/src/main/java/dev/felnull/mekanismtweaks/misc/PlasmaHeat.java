package dev.felnull.mekanismtweaks.misc;

public class PlasmaHeat {

    private final double burnTemperature, capacity;

    public PlasmaHeat(double burnTemperature, double capacity, double volume) {
        this.burnTemperature = burnTemperature;
        this.capacity = capacity * volume / 100;
    }

    public double heat(double temperature) {
        return Math.max(0, temperature) * capacity;
    }

    public double temperature(double heat) {
        return Math.max(0, heat) / capacity;
    }

    public double laser(double temperature, double energy) {
        double start = Math.max(0, temperature);
        double target = laserInput(start) + energy / capacity;
        double low = start, high = start + energy / capacity;
        for (int i = 0; i < 60; i++) {
            double middle = low + (high - low) / 2;
            if (laserInput(middle) < target) low = middle;
            else high = middle;
        }
        return low + (high - low) / 2;
    }

    private double laserInput(double temperature) {
        return temperature + 9 * burnTemperature * Math.pow(temperature / burnTemperature, 2.5);
    }

    public double conduct(double temperature, double caseTemperature, double caseCapacity, double conductivity, double walls) {
        double difference = temperature - caseTemperature;
        if (Math.abs(difference) < 1E-3) return 0;
        double perKelvin = 1 / (1 / capacity + 1 / caseCapacity);
        return difference * perKelvin * (1 - Math.pow(1 - conductivity, walls / perKelvin));
    }

}
