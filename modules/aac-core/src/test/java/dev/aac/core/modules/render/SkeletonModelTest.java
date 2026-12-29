package dev.aac.core.modules.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.aac.core.modules.render.SkeletonModel.Bone;
import java.util.List;
import org.junit.jupiter.api.Test;

class SkeletonModelTest {

    @Test
    void humanoidReturnsSixBonesInAnUnmodifiableList() {
        List<Bone> bones = SkeletonModel.humanoid(0, 0, 0, 2);

        assertEquals(6, bones.size());
        assertThrows(UnsupportedOperationException.class, () -> bones.set(0, bones.get(1)));
        assertThrows(UnsupportedOperationException.class, () -> bones.remove(0));
    }

    @Test
    void endpointsScaleWithHeightAndTranslateWithFeet() {
        List<Bone> bones = SkeletonModel.humanoid(3, 4, -5, 2);

        assertEquals(new Bone("spine", 3, 5, -5, 3, 5.5F, -5), bones.get(0));
        assertEquals(new Bone("left_arm", 3, 5.44F, -5, 2.3F, 4.74F, -5), bones.get(1));
        assertEquals(new Bone("right_arm", 3, 5.44F, -5, 3.7F, 4.74F, -5), bones.get(2));
        assertEquals(new Bone("left_leg", 3, 5, -5, 2.76F, 4, -5), bones.get(3));
        assertEquals(new Bone("right_leg", 3, 5, -5, 3.24F, 4, -5), bones.get(4));
        assertEquals(new Bone("head", 3, 5.56F, -5, 3, 6, -5), bones.get(5));
    }

    @Test
    void zeroAndNegativeHeightsDefaultToOnePointEight() {
        List<Bone> expected = SkeletonModel.humanoid(1, 0, 2, 1.8);

        assertEquals(1.8F, expected.get(5).y2);
        assertEquals(expected, SkeletonModel.humanoid(1, 0, 2, 0));
        assertEquals(expected, SkeletonModel.humanoid(1, 0, 2, -2));
    }

    @Test
    void boneEqualityUsesNameAndBothEndpoints() {
        Bone bone = new Bone("spine", 1, 2, 3, 4, 5, 6);
        Bone copy = new Bone("spine", 1, 2, 3, 4, 5, 6);

        assertEquals(bone, copy);
        assertEquals(bone.hashCode(), copy.hashCode());
        assertNotEquals(bone, new Bone("head", 1, 2, 3, 4, 5, 6));
        assertNotEquals(bone, new Bone("spine", 0, 2, 3, 4, 5, 6));
        assertNotEquals(bone, new Bone("spine", 1, 2, 3, 4, 5, 0));
    }

    @Test
    void eachBoneHasItsPackedArgbColor() {
        assertArrayEquals(new int[] {0xFFFF5555}, SkeletonModel.boneColor("head"));
        assertArrayEquals(new int[] {0xFFFFAA00}, SkeletonModel.boneColor("spine"));
        assertArrayEquals(new int[] {0xFF55FF55}, SkeletonModel.boneColor("left_arm"));
        assertArrayEquals(new int[] {0xFF55FF55}, SkeletonModel.boneColor("right_arm"));
        assertArrayEquals(new int[] {0xFF5599FF}, SkeletonModel.boneColor("left_leg"));
        assertArrayEquals(new int[] {0xFF5599FF}, SkeletonModel.boneColor("right_leg"));
    }

    @Test
    void unknownAndNullBoneNamesUseWhite() {
        assertArrayEquals(new int[] {0xFFFFFFFF}, SkeletonModel.boneColor("tail"));
        assertArrayEquals(new int[] {0xFFFFFFFF}, SkeletonModel.boneColor(null));
    }
}
