package net.mineskycustom.custom;

import net.mineskycustom.custom.blocks.CustomBlock;
import net.mineskycustom.custom.crops.CustomCrop;
import net.mineskycustom.custom.plants.CustomPlant;

public class CustomObject {

    private final Object object;
    private final int type;

    public CustomObject(Object object) {
        this.object = object;
        if (object instanceof CustomBlock) {
            this.type = 0;
        } else if (object instanceof CustomPlant) {
            this.type = 1;
        } else if (object instanceof CustomCrop) {
            this.type = 2;
        } else {
            this.type = -1;
        }
    }

    public String plantOrBlock() {
        if (isCustomBlock()) return "block";
        if (isCustomCrop()) return "crop";
        return "plant";
    }

    public Object getObject() {
        return object;
    }

    public boolean isCustomPlant() {
        return type == 1;
    }

    public boolean isCustomBlock() {
        return type == 0;
    }

    public boolean isCustomCrop() {
        return type == 2;
    }
}