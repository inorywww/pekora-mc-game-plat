package dev.gameplat.common.game;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.saveddata.SavedData;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** 战绩的去重记录与累计值须作为一份世界数据原子替换。 */
public abstract class AtomicStatsData extends SavedData {
    // 原版在 IOException 后也会清除脏标。只有完整替换成功才确认保存。
    @Override
    public void save(File file) {
        if (!isDirty()) return;
        Path target = file.toPath();
        try {
            var root = new CompoundTag();
            root.put("data", save(new CompoundTag()));
            NbtUtils.addCurrentDataVersion(root);
            Path temp = Files.createTempFile(target.getParent(), file.getName(), ".tmp");
            try {
                NbtIo.writeCompressed(root, temp.toFile());
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                setDirty(false);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException | RuntimeException ex) {
            LogUtils.getLogger().error("Stats save failed, keeping dirty flag for retry {}", target, ex);
        }
    }
}
