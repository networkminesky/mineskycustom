package net.mineskycustom.custom;

public record HardnessResult(int hardness, boolean usingRightTool) {
    public HardnessResult {
        if (hardness == 0)
            hardness = 4;

        if (hardness <= -5)
            hardness = 0;

        if (hardness <= -3)
            hardness = 1;

        if (hardness == -2)
            hardness = 2;

        if (hardness < 0)
            hardness = 3;
    }
}
