import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/** 只核对目标 MC 的离线身份预期。实际登录以集成服玩家列表为准。 */
public final class OfflineIdentityTest {
    static UUID check(String name) {
        UUID expected = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        UUID actual = UUIDUtil.m_235879_(name);
        if (!actual.equals(expected) || !actual.equals(UUIDUtil.m_235885_(UUIDUtil.m_235881_(actual)))) {
            throw new AssertionError("Unexpected name mapping or UUID round trip for " + name);
        }
        return actual;
    }

    public static void main(String[] args) {
        UUID a = check("TableA"), b = check("TableB");
        if (a.equals(b) || !a.equals(check("TableA")) || !b.equals(check("TableB"))
                || b.equals(check("tableb"))) {
            throw new AssertionError("Names must be distinct, case-sensitive and repeatable");
        }
        System.out.println("PASS Minecraft 1.20.1 UUID mapping and int array round trip");
    }
}
