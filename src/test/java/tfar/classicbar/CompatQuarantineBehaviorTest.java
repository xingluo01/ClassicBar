package tfar.classicbar;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompatQuarantineBehaviorTest {

  // SourceSet excludes were removed once the compat overlays became active sources.
  private static final List<String> ACTIVE_VANILLA_OVERLAYS = List.of(
          "Health",
          "Armor",
          "Absorption",
          "Hunger",
          "ArmorToughness",
          "MountHealth",
          "Air",
          "Thirst"
  );
  // VAMP-003: Blood is an independent overlay registered in EventHandler.
  // Each still-quarantined overlay has its own token below.
  private static final List<String> COMPAT_SOURCE_TOKENS = List.of(
          "VampirismHelper",
          "import tfar.classicbar.impl.overlays.mod.Stamina",
          "import tfar.classicbar.impl.overlays.mod.Feathers",
          "new StaminaB(",
          "new Feathers("
  );
  // Blood is an active overlay registered from ModOverlays; no other active source may reference it.
  private static final List<String> VAMPIRISM_ACTIVE_TOKENS = List.of(
          "new Blood()",
          "Blood.isVampireBloodActive",
          "impl.overlays.mod.Blood"
  );
  private static final String EVENT_HANDLER_RELATIVE = "tfar/classicbar/client/EventHandler.java";
  private static final String MOD_OVERLAYS_RELATIVE = "tfar/classicbar/register/ModOverlays.java";
  // The thirst adapters sit in the quarantined mod/ directory, so the token scans above exempt them.
  // These two invariants are what keeps the adapter boundary from being bypassed silently.
  private static final String THIRST_OVERLAY_RELATIVE = "src/main/java/tfar/classicbar/impl/overlays/mod/Thirst.java";
  private static final String THIRST_SOURCES_RELATIVE = "src/main/java/tfar/classicbar/impl/overlays/mod/ThirstSources.java";
  private static final List<String> THIRST_UPSTREAM_TOKENS = List.of(
          "dev.ghen.thirst.api",
          "cn.mlus.thirst.api",
          "com.thirstwastaken2.api",
          "toughasnails.api",
          "ModAttachment"
  );
  private static final List<String> NETWORK_RESTORE_TOKENS = List.of(
          "ClassicBarNetwork",
          "SyncHandler",
          "VanillaFoodDataPayload",
          "RegisterPayloadHandlersEvent",
          "PlayerLoggedOutEvent",
          "PacketDistributor",
          "NetworkRegistry",
          "SimpleChannel",
          "presentOnServer"
  );

  @Test
  void buildGradleKeepsCompatSourcesQuarantinedAndDocumentsTheBoundary() throws IOException {
    String buildGradle = readProjectFile("build.gradle");

    assertTrue(extractSourceSetExcludes(buildGradle).isEmpty(),
            "build.gradle should not re-add sourceSet excludes now that the compat overlays are active: "
                    + extractSourceSetExcludes(buildGradle));
    assertTrue(buildGradle.contains("TASK-04 compat quarantine"),
            "build.gradle should document that the quarantine is an intentional TASK-04 boundary");
    assertTrue(buildGradle.contains("separate recovery task"),
            "build.gradle should document that each compat restore remains a separate recovery task");
  }

  @Test
  void activeSourcesDoNotReferenceQuarantinedCompatOrNetworkRestores() throws IOException {
    List<String> violations = new ArrayList<>();
    Path sourceRoot = projectFile("src/main/java");

    try (var files = Files.walk(sourceRoot)) {
      for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
        String relativePath = sourceRoot.relativize(file).toString().replace('\\', '/');
        if (isQuarantinedSource(relativePath)) {
          continue;
        }

        String text = Files.readString(file);

        // Check general compat tokens (excludes Blood which we handle separately)
        for (String token : COMPAT_SOURCE_TOKENS) {
          if (text.contains(token)) {
            violations.add(relativePath + " -> compat token " + token);
          }
        }

        // Check Vampirism-active tokens: only the active registration point may contain them
        if (!relativePath.equals(MOD_OVERLAYS_RELATIVE)) {
          for (String token : VAMPIRISM_ACTIVE_TOKENS) {
            if (text.contains(token)) {
              violations.add(relativePath + " -> vampirism-active token " + token
                      + " (only ModOverlays.java may reference Blood)");
            }
          }
        }

        for (String token : NETWORK_RESTORE_TOKENS) {
          if (text.contains(token)) {
            violations.add(relativePath + " -> network token " + token);
          }
        }
      }
    }

    assertTrue(violations.isEmpty(), "Active sources should stay on the pure-client vanilla path without compat/network restores: " + violations);
  }

  @Test
  void negativeTokenTablesCanReportInjectedViolations() {
    // A negative token table that matches nothing is worthless: an empty table would make the
    // scans in this class pass vacuously, so guard the tables themselves.
    assertFalse(COMPAT_SOURCE_TOKENS.isEmpty(), "COMPAT_SOURCE_TOKENS must keep at least one quarantined token");
    assertFalse(VAMPIRISM_ACTIVE_TOKENS.isEmpty(), "VAMPIRISM_ACTIVE_TOKENS must keep at least one Blood token");
    assertFalse(NETWORK_RESTORE_TOKENS.isEmpty(), "NETWORK_RESTORE_TOKENS must keep at least one network token");
    for (String token : COMPAT_SOURCE_TOKENS) {
      assertFalse(findForbiddenTokens("import " + token + ";", List.of(token)).isEmpty(),
              "COMPAT_SOURCE_TOKENS should flag " + token);
    }
    for (String token : VAMPIRISM_ACTIVE_TOKENS) {
      assertFalse(findForbiddenTokens("    " + token, List.of(token)).isEmpty(),
              "VAMPIRISM_ACTIVE_TOKENS should flag " + token);
    }
    for (String token : NETWORK_RESTORE_TOKENS) {
      assertFalse(findForbiddenTokens("    " + token, List.of(token)).isEmpty(),
              "NETWORK_RESTORE_TOKENS should flag " + token);
    }
  }

  @Test
  void eventHandlerRegistersVanillaOverlaysOnly() throws IOException {
    String eventHandler = readProjectFile("src/main/java/tfar/classicbar/client/EventHandler.java");
    String modOverlays = readProjectFile("src/main/java/tfar/classicbar/register/ModOverlays.java");

    // Battle-04 centralization moved overlay wiring into ModOverlays, called from the mod constructor
    for (String overlayClass : ACTIVE_VANILLA_OVERLAYS) {
      assertTrue(modOverlays.contains("new " + overlayClass + "()"), "Active overlays should keep " + overlayClass + " in the vanilla overlay registry");
    }

    // Blood is an independent overlay registered from ModOverlays (active source).
    assertTrue(modOverlays.contains("new Blood()"), "ModOverlays should instantiate Blood (independent overlay)");
    assertTrue(eventHandler.contains("public static void register(BarOverlay"), "EventHandler should expose the overlay registration entry point");

    // Other compat overlays (Stamina, Feathers) must remain quarantined
    List<String> otherCompatTokens = List.of("new StaminaB(", "new Feathers(");
    List<String> otherHits = findForbiddenTokens(modOverlays, otherCompatTokens);
    assertTrue(otherHits.isEmpty(), "ModOverlays should not register other quarantined compat overlays: " + otherHits);
  }



  @Test
  void metadataDoesNotClaimThirdPartyCompatSupport() throws IOException {
    String metadata = readProjectFile("src/main/resources/META-INF/neoforge.mods.toml");

    assertTrue(validateThirdPartyDependencyBlocks(metadata).isEmpty(), "Metadata should not declare third-party compat as restored or required");

    String brokenMetadata = metadata + "\n[[dependencies.classicbar]]\nmodId=\"parcool\"\ntype=\"optional\"\nversionRange=\"[1,)\"\nordering=\"NONE\"\nside=\"CLIENT\"\n";
    assertFalse(validateThirdPartyDependencyBlocks(brokenMetadata).isEmpty(), "Dependency validation should fail if any quarantined compat dependency block is added");
  }

  @Test
  void modSupportMessagingKeepsCompatReservedAndDocumentsFeathersGap() throws IOException {
    String enUs = readProjectFile("src/main/resources/assets/classicbar/lang/en_us.json");
    String zhCn = readProjectFile("src/main/resources/assets/classicbar/lang/zh_cn.json");

    assertFalse(enUs.contains("TASK-03") || enUs.contains("TASK-04"), "en_us should not leak internal task labels into user-visible lang text");
    assertFalse(zhCn.contains("TASK-03") || zhCn.contains("TASK-04"), "zh_cn should not leak internal task labels into user-visible lang text");
    assertTrue(enUs.contains("Compatibility toggles for third-party mods."), "en_us should describe the mod support section");
    assertTrue(zhCn.contains("第三方模组的兼容开关。"), "zh_cn should describe the mod support section");
    // CONTRIBUTING 9.2: entries describe the real behaviour instead of "reserved" wording
    assertTrue(enUs.contains("Tough As Nails support is not implemented in this build."), "en_us should state the Tough As Nails gap without reserved wording");
    // VAMP-003: Vampirism is no longer reserved; it has active blood bar support
    assertTrue(enUs.contains("Compatibility section for Vampirism blood bar."), "en_us should describe active Vampirism blood bar support");
    assertTrue(enUs.contains("Vampirism Blood Bar"), "en_us should have Vampirism Blood Bar toggle name");
    assertTrue(enUs.contains("Enable Vampirism blood bar support (enabled by default when Vampirism is installed)."), "en_us should describe the Vampirism toggle effect");
    assertTrue(enUs.contains("ParCool support is not implemented in this build."), "en_us should state the ParCool gap without reserved wording");
    // Feathers has no compatible NeoForge 1.21.1 build, so it carries no config entry at all
    assertFalse(enUs.contains("classicbar.config.mod_support.feathers"), "en_us should not carry a Feathers config entry without a compatible build");
    assertTrue(enUs.contains("Enabling this toggle does not restore Tough As Nails support in this build."), "en_us should explain that reserved toggles stay inactive in this build");
    assertTrue(zhCn.contains("当前版本未实现 Tough As Nails 支持，该开关当前不生效。"), "zh_cn should state the Tough As Nails gap without reserved wording");
    // VAMP-003: Vampirism is no longer reserved in zh_cn
    assertTrue(zhCn.contains("Vampirism 血液状态栏兼容设置。"), "zh_cn should describe active Vampirism blood bar support");
    assertTrue(zhCn.contains("Vampirism 血液状态栏"), "zh_cn should have Vampirism blood bar toggle name");
    assertTrue(zhCn.contains("启用 Vampirism 血液状态栏支持（安装 Vampirism 后默认启用）。"), "zh_cn should describe the Vampirism toggle effect");
    assertTrue(zhCn.contains("当前版本未实现 ParCool 支持，该开关当前不生效。"), "zh_cn should state the ParCool gap without reserved wording");
    assertFalse(zhCn.contains("目前没有兼容的 NeoForge 1.21.1 构件"), "zh_cn should not keep the removed Feathers entry");
    assertTrue(zhCn.contains("启用该开关当前不生效。"), "zh_cn should explain that reserved toggles stay inactive in this build");

    // Simulate regression: remove the "Reserved compatibility section for" qualifier from Tough As Nails
    String brokenEnUs = enUs.replace("Reserved compatibility section for Tough As Nails. No active effect in this build.",
            "Compatibility section for Tough As Nails.");
    assertFalse(collectModSupportMessagingFailures(brokenEnUs, zhCn).isEmpty(), "Messaging verifier should fail if reserved compat wording regresses");
  }

  @Test
  void thirstOverlayKeepsUpstreamTypesInsideItsAdapters() throws IOException {
    // Registering an upstream type in the overlay itself would fail during class initialization,
    // where the adapters' failure handling no longer applies.
    String overlay = readProjectFile(THIRST_OVERLAY_RELATIVE);

    for (String token : THIRST_UPSTREAM_TOKENS) {
      assertFalse(overlay.contains(token),
              "Thirst overlay should reach thirst mods only through its adapters, found: " + token);
    }
    assertTrue(overlay.contains("ThirstSources.read("), "Thirst overlay should read thirst data through ThirstSources");
    assertTrue(overlay.contains("ThirstSources.previewDrink("), "Thirst overlay should preview drinks through ThirstSources");
  }

  @Test
  void thirstAdaptersKeepHistoricPriorityOrder() throws IOException {
    // Thirst Was Taken and Thirst Was Reclaimed share the mod id "thirst", so the probe order is the
    // only thing that decides which adapter wins; Thirst Was Taken 2 has its own mod id and takes
    // precedence over the legacy pair when both are installed.
    String sources = readProjectFile(THIRST_SOURCES_RELATIVE);

    int toughAsNails = sources.indexOf("new ToughAsNailsSource()");
    int taken2 = sources.indexOf("new ThirstTaken2Source()");
    int taken = sources.indexOf("new ThirstTakenSource()");
    int reclaimed = sources.indexOf("new ThirstReclaimedSource()");

    assertTrue(toughAsNails >= 0 && taken2 >= 0 && taken >= 0 && reclaimed >= 0,
            "ThirstSources should list all four thirst adapters");
    assertTrue(toughAsNails < taken2, "Tough As Nails should keep its historic first probe position");
    assertTrue(taken2 < taken, "Thirst Was Taken 2 should be probed before the legacy thirst pair");
    assertTrue(taken < reclaimed, "Thirst Was Taken should be probed before Thirst Was Reclaimed");
  }

  @Test
  void thirstWasTaken2SupportUsesPublicApiAndHidesNativeHudLayer() throws IOException {
    String adapter = readProjectFile("src/main/java/tfar/classicbar/impl/overlays/mod/ThirstTaken2Source.java");
    String sources = readProjectFile(THIRST_SOURCES_RELATIVE);
    String modOverlays = readProjectFile("src/main/java/tfar/classicbar/register/ModOverlays.java");
    String eventHandler = readProjectFile("src/main/java/tfar/classicbar/client/EventHandler.java");
    String metadata = readProjectFile("src/main/resources/META-INF/neoforge.mods.toml");

    assertTrue(adapter.contains("com.thirstwastaken2.api.ThirstApi"),
            "TWT2 adapter should target its public API package");
    for (String call : List.of("ThirstApi.isEnabled(", "ThirstApi.thirst(", "ThirstApi.quenched(",
            "ThirstApi.thirstValues(")) {
      assertTrue(adapter.contains(call), "TWT2 adapter should read through the public API: " + call);
    }
    assertTrue(modOverlays.contains("isLoaded(\"thirstwastaken2\")"),
            "ModOverlays should register the Thirst overlay when only Thirst Was Taken 2 is installed");
    assertTrue(sources.contains("isLoaded(\"thirstwastaken2\")"),
            "ThirstSources should include Thirst Was Taken 2 in its loaded-but-unmatched warning");
    assertTrue(eventHandler.contains("\"thirstwastaken2\"") && eventHandler.contains("\"thirst_bar\""),
            "EventHandler should target the TWT2 native thirst bar layer");
    assertTrue(eventHandler.contains("resolveOverlayRenderState(\"thirst_level\", player)"),
            "TWT2 native layer cancellation should follow the thirst_level overlay state");
    assertTrue(metadata.contains("modId=\"thirstwastaken2\""),
            "Metadata should declare the optional Thirst Was Taken 2 dependency");
  }

  private static Set<String> extractSourceSetExcludes(String buildGradle) {
    Matcher matcher = Pattern.compile("exclude '([^']+)'").matcher(buildGradle);
    Set<String> excludes = new LinkedHashSet<>();
    while (matcher.find()) {
      excludes.add(matcher.group(1));
    }
    return excludes;
  }


  private static List<String> findForbiddenTokens(String text, List<String> tokens) {
    List<String> hits = new ArrayList<>();
    for (String token : tokens) {
      if (text.contains(token)) {
        hits.add(token);
      }
    }
    return hits;
  }

  private static boolean isQuarantinedSource(String relativePath) {
    return relativePath.startsWith("tfar/classicbar/impl/overlays/mod/");
  }

  private static List<String> validateThirdPartyDependencyBlocks(String metadata) {
    List<String> failures = new ArrayList<>();
    Matcher matcher = Pattern.compile("\\[\\[dependencies\\.classicbar\\]\\](.*?)(?=\\n\\[\\[dependencies\\.classicbar\\]\\]|\\z)", Pattern.DOTALL).matcher(metadata);
    while (matcher.find()) {
      String block = matcher.group(1);
      for (String modId : List.of("parcool", "feathers")) {
        if (block.contains("modId=\"" + modId + "\"")) {
          failures.add(modId + " dependency block must stay absent during the first-pass compat quarantine");
        }
      }
    }
    return failures;
  }

  private static List<String> collectModSupportMessagingFailures(String enUs, String zhCn) {
    List<String> failures = new ArrayList<>();
    if (enUs.contains("TASK-03") || enUs.contains("TASK-04")) {
      failures.add("en_us leaked internal task labels");
    }
    if (!enUs.contains("Reserved compatibility section for Tough As Nails. No active effect in this build.")) {
      failures.add("missing en_us stable Tough As Nails wording");
    }
    if (!enUs.contains("no compatible NeoForge 1.21.1 build is currently available")) {
      failures.add("missing en_us Feathers build gap wording");
    }
    if (zhCn.contains("TASK-03") || zhCn.contains("TASK-04")) {
      failures.add("zh_cn leaked internal task labels");
    }
    if (!zhCn.contains("为 Tough As Nails 兼容功能预留。本版本中没有实际效果。")) {
      failures.add("missing zh_cn stable Tough As Nails wording");
    }
    if (!zhCn.contains("目前没有兼容的 NeoForge 1.21.1 构件")) {
      failures.add("missing zh_cn Feathers build gap wording");
    }
    return failures;
  }

  private static String readProjectFile(String relativePath) throws IOException {
    return Files.readString(projectFile(relativePath));
  }

  private static Path projectFile(String relativePath) {
    String projectDir = System.getProperty("classicbar.projectDir");
    if (projectDir == null || projectDir.isBlank()) {
      throw new IllegalStateException("Missing classicbar.projectDir test property");
    }
    return Path.of(projectDir).resolve(relativePath);
  }
}
