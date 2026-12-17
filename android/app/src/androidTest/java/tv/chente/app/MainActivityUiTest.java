package tv.chente.app;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.rule.ActivityTestRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;

@RunWith(AndroidJUnit4.class)
public class MainActivityUiTest {
    @Rule public ActivityTestRule<MainActivity> activityRule =
        new ActivityTestRule<>(MainActivity.class);

    @Test public void appLaunchesWithChenteIptvBrandAndLivePlayer() {
        onView(withText(containsString("CHENTE IPTV"))).check(matches(isDisplayed()));
        onView(withText("FÚTBOL EN VIVO + MÚSICA\\nPartidos, eventos, radios y conciertos"))
            .check(matches(isDisplayed()));
        onView(withText("CANALES DISPONIBLES")).check(matches(isDisplayed()));
    }

    @Test public void footballAndMusicAreTheOnlyPrimaryContentSections() {
        onView(withText("⚽  Fútbol en vivo")).check(matches(isDisplayed()));
        onView(withText("♫  Música y conciertos")).check(matches(isDisplayed()));
        onView(withText("♫  Música y conciertos")).perform(click());
        onView(withText("EXPLORAR CATEGORÍAS")).check(matches(isDisplayed()));
        onView(withText("⚽  Fútbol en vivo")).perform(click());
        onView(withText("CANALES DISPONIBLES")).check(matches(isDisplayed()));
    }

    @Test public void refreshControlIsAvailable() {
        onView(withText("↻ Actualizar")).check(matches(isDisplayed()));
    }
}
