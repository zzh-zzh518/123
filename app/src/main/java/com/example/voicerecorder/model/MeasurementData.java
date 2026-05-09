package com.example.voicerecorder.model;

/**
 * Snapshot of inspection measurements used for judgment and export.
 * Outer/height grids use {@link Double#NaN} for unset cells until filled from UI or voice.
 */
public class MeasurementData {

    private static final double OUTER_MIN = -10.0;
    private static final double OUTER_MAX = 0.0;
    private static final double HEIGHT_MIN = -50.0;
    private static final double HEIGHT_MAX = -10.0;
    /** Same convention as {@link com.example.voicerecorder.MainActivity#INSULATION_CHOICE_GT}. */
    private static final int INSULATION_PASS_GT = 2;

    private double[] outerDeviations;
    private Double ellipticity;
    private Double conicity;
    private double[] heightDeviations;
    private Double parallelism;
    private Double warpage;
    private Double verticalDifference;
    private Double outerCoatingThickness;
    private Double endCoatingThickness;
    private Double outerRoughness;
    private Double endRoughness;
    private Integer insulationChoice;
    private Double capacitance;
    private Boolean appearance;

    public MeasurementData() {
        outerDeviations = new double[]{Double.NaN, Double.NaN, Double.NaN, Double.NaN};
        heightDeviations = new double[]{Double.NaN, Double.NaN};
    }

    public double[] getOuterDeviations() {
        return outerDeviations;
    }

    public void setOuterDeviations(double[] outerDeviations) {
        this.outerDeviations = outerDeviations;
    }

    public Double getEllipticity() {
        return ellipticity;
    }

    public void setEllipticity(Double ellipticity) {
        this.ellipticity = ellipticity;
    }

    public Double getConicity() {
        return conicity;
    }

    public void setConicity(Double conicity) {
        this.conicity = conicity;
    }

    public double[] getHeightDeviations() {
        return heightDeviations;
    }

    public void setHeightDeviations(double[] heightDeviations) {
        this.heightDeviations = heightDeviations;
    }

    public Double getParallelism() {
        return parallelism;
    }

    public void setParallelism(Double parallelism) {
        this.parallelism = parallelism;
    }

    public Double getWarpage() {
        return warpage;
    }

    public void setWarpage(Double warpage) {
        this.warpage = warpage;
    }

    public Double getVerticalDifference() {
        return verticalDifference;
    }

    public void setVerticalDifference(Double verticalDifference) {
        this.verticalDifference = verticalDifference;
    }

    public Double getOuterCoatingThickness() {
        return outerCoatingThickness;
    }

    public void setOuterCoatingThickness(Double outerCoatingThickness) {
        this.outerCoatingThickness = outerCoatingThickness;
    }

    public Double getEndCoatingThickness() {
        return endCoatingThickness;
    }

    public void setEndCoatingThickness(Double endCoatingThickness) {
        this.endCoatingThickness = endCoatingThickness;
    }

    public Double getOuterRoughness() {
        return outerRoughness;
    }

    public void setOuterRoughness(Double outerRoughness) {
        this.outerRoughness = outerRoughness;
    }

    public Double getEndRoughness() {
        return endRoughness;
    }

    public void setEndRoughness(Double endRoughness) {
        this.endRoughness = endRoughness;
    }

    public Integer getInsulationChoice() {
        return insulationChoice;
    }

    public void setInsulationChoice(Integer insulationChoice) {
        this.insulationChoice = insulationChoice;
    }

    public Double getCapacitance() {
        return capacitance;
    }

    public void setCapacitance(Double capacitance) {
        this.capacitance = capacitance;
    }

    public Boolean isAppearance() {
        return appearance;
    }

    public void setAppearance(Boolean appearance) {
        this.appearance = appearance;
    }

    public boolean isComplete() {
        if (outerDeviations == null || outerDeviations.length != 4) {
            return false;
        }
        for (double v : outerDeviations) {
            if (Double.isNaN(v)) {
                return false;
            }
        }
        if (heightDeviations == null || heightDeviations.length != 2) {
            return false;
        }
        for (double v : heightDeviations) {
            if (Double.isNaN(v)) {
                return false;
            }
        }
        return ellipticity != null
                && conicity != null
                && parallelism != null
                && warpage != null
                && verticalDifference != null
                && outerCoatingThickness != null
                && endCoatingThickness != null
                && outerRoughness != null
                && endRoughness != null
                && insulationChoice != null
                && capacitance != null
                && appearance != null;
    }

    public boolean isOuterDeviationsQualified() {
        if (outerDeviations == null || outerDeviations.length != 4) {
            return false;
        }
        for (double v : outerDeviations) {
            if (Double.isNaN(v) || v < OUTER_MIN || v > OUTER_MAX) {
                return false;
            }
        }
        return true;
    }

    public boolean isHeightDeviationsQualified() {
        if (heightDeviations == null || heightDeviations.length != 2) {
            return false;
        }
        for (double v : heightDeviations) {
            if (Double.isNaN(v) || v < HEIGHT_MIN || v > HEIGHT_MAX) {
                return false;
            }
        }
        return true;
    }

    /** Insulation performance “＞1” tier ({@code INSULATION_CHOICE_GT}) passes. */
    public boolean isInsulationChoicePassing() {
        return insulationChoice != null && insulationChoice == INSULATION_PASS_GT;
    }
}
