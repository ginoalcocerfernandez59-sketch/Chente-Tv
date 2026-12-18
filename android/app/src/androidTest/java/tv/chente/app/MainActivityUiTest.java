package tv.chente.app;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.rule.ActivityTestRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static org.hamcrest.Matchers.containsString;

@RunWith(AndroidJUnit4.class)
public class MainActivityUiTest {
    @Rule public ActivityTestRule<MainActivity> activityRule =
        new ActivityTestRule<>(MainActivity.class);

    @Test public void appLaunchesWithApprovedChenteIptvFootballLayout() {
        onView(withText(containsString("CHENTE IPTV"))).check(matches(isDisplayed()));
        onView(withText("⚽  Fútbol en vivo")).check(matches(isDisplayed()));
        onView(withText("VER CANALES DE FÚTBOL")).check(matches(isDisplayed()));
        onView(withText("CANALES EN ESPAÑOL")).perform(scrollTo()).check(matches(isDisplayed()));
        onView(withText("CANALES EN PORTUGUÊS · BRASIL")).perform(scrollTo()).check(matches(isDisplayed()));
    }

    @Test public void boliviaOfficialAccessShowsUnitelAndEntelSignalsSeparately() {
        onView(withText("VER CANALES DE FÚTBOL")).perform(click());
        onView(withText(containsString("CANALES DE BOLIVIA"))).perform(scrollTo()).check(matches(isDisplayed()));
        onView(withText("▶  ENTEL GOL · CANAL 56")).perform(scrollTo()).check(matches(isDisplayed()));
        onView(withText("▶  ENTEL GOL+ · CANAL 57")).perform(scrollTo()).check(matches(isDisplayed()));
        onView(withText("▶  FÚTBOL CANAL · CANAL 59")).perform(scrollTo()).check(matches(isDisplayed()));
        onView(withText("▶  UNITEL SANTA CRUZ · EN VIVO")).perform(scrollTo()).check(matches(isDisplayed()));
    }

    @Test public void appShowsApprovedMusicNavigation() {
        onView(withText("♫  Música")).check(matches(isDisplayed())).perform(click());
        onView(withText("♫  MÚSICA EN VIVO")).check(matches(isDisplayed()));
        onView(withText("↻  ACTUALIZAR MÚSICA")).check(matches(isDisplayed()));
        onView(withText("♫  Música y conciertos")).check(doesNotExist());
    }
}
