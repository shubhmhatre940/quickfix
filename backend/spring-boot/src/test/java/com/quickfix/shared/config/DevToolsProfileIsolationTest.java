package com.quickfix.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.quickfix.admin.application.LocalPilotTechniciansSeeder;
import com.quickfix.admin.web.LocalDevPilotSeedController;
import com.quickfix.whatsapp.application.LocalDevOutboxService;
import com.quickfix.whatsapp.web.LocalDevOutboxController;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Profiles;
import org.springframework.mock.env.MockEnvironment;

/**
 * Verifies Phase 5 local dev/test tools (synthetic 6-technician seeder and masked outbox viewer)
 * are strictly restricted to local/test profiles and forbidden in staging and production.
 */
class DevToolsProfileIsolationTest {

    private static final List<Class<?>> LOCAL_DEV_CLASSES = List.of(
            LocalPilotTechniciansSeeder.class,
            LocalDevPilotSeedController.class,
            LocalDevOutboxService.class,
            LocalDevOutboxController.class);

    @Test
    void devToolsActivateOnlyInLocalAndTestProfilesAndNeverInStagingOrProduction() {
        MockEnvironment localEnv = new MockEnvironment().withProperty("spring.profiles.active", "local");
        MockEnvironment testEnv = new MockEnvironment().withProperty("spring.profiles.active", "test");
        MockEnvironment stagingEnv = new MockEnvironment().withProperty("spring.profiles.active", "staging");
        MockEnvironment prodEnv = new MockEnvironment().withProperty("spring.profiles.active", "production");

        for (Class<?> clazz : LOCAL_DEV_CLASSES) {
            Profile profileAnnotation = clazz.getAnnotation(Profile.class);
            assertThat(profileAnnotation)
                    .as("%s must carry @Profile({\"local\", \"test\"})", clazz.getSimpleName())
                    .isNotNull();
            String[] allowed = profileAnnotation.value();
            assertThat(Arrays.asList(allowed)).containsExactlyInAnyOrder("local", "test");

            Profiles expr = Profiles.of(allowed);
            assertThat(localEnv.acceptsProfiles(expr)).isTrue();
            assertThat(testEnv.acceptsProfiles(expr)).isTrue();
            assertThat(stagingEnv.acceptsProfiles(expr))
                    .as("%s must be FORBIDDEN in staging", clazz.getSimpleName())
                    .isFalse();
            assertThat(prodEnv.acceptsProfiles(expr))
                    .as("%s must be FORBIDDEN in production", clazz.getSimpleName())
                    .isFalse();
        }
    }
}
