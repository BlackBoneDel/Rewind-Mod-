package dev.rewind.core.arch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * TC-F0-M1-03: ArchUnit anti-cheat guard (INV-01 + :vulkan-bridge isolation).
 * Runs under Gradle (ArchUnit on the test classpath). The local ECJ harness
 * skips this package (see tools/localtest/run_tests.sh) and enforces the same
 * rules with a source-level scan instead (SourceAntiCheatScanTest).
 */
class ArchAntiCheatTest {

    private static JavaClasses importAll() {
        return new ClassFileImporter().importPackages("dev.rewind");
    }

    @Test
    void noNetworkPacketInterception() {
        JavaClasses classes = importAll();
        noClasses().should().dependOnClassesThat()
                .resideInAnyPackage("io.netty..")
                .check(classes);
        noClasses().should().dependOnClassesThat()
                .resideInAnyPackage("net.minecraft.network..")
                .check(classes);
        noClasses().should().dependOnClassesThat()
                .haveNameMatching(".*(Connection|PacketDecoder|PacketEncoder|"
                        + "ClientCommonPacketListenerImpl).*")
                .check(classes);
    }

    @Test
    void vulkanBridgeNeverTouchesOpenGL() {
        JavaClasses classes = importAll();
        noClasses().should().dependOnClassesThat()
                .resideInAnyPackage("org.lwjgl.opengl..")
                .check(classes);
    }

    @Test
    void coreStaysPure() {
        JavaClasses classes = new ClassFileImporter().importPackages("dev.rewind.core");
        noClasses().should().dependOnClassesThat()
                .resideInAnyPackage("net.minecraft..", "com.mojang..", "org.lwjgl..")
                .check(classes);
    }
}
