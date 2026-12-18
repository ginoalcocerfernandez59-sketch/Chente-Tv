package tv.chente.app;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.action.ViewActions;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.espresso.assertion.ViewAssertions;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static org.hamcrest.Matchers.containsString;

@RunWith(AndroidJUnit4.class)
public class MainActivitySmokeTest {

    @Test
    public void appLaunchesAndShowsApprovedSections() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Espresso.onView(ViewMatchers.withText(containsString("CHENTE IPTV"))).check(ViewAssertions.matches(isDisplayed()));
            Espresso.onView(ViewMatchers.withText(containsString("Fútbol en vivo")))
                    .check(ViewAssertions.matches(isDisplayed()));
            Espresso.onView(ViewMatchers.withText(containsString("Música")))
                    .check(ViewAssertions.matches(isDisplayed()));
        }
    }

    @Test
    public void musicNavigationOpensMusicSection() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Espresso.onView(ViewMatchers.withText(containsString("Música"))).perform(ViewActions.click());
            Espresso.onView(ViewMatchers.withText("♫  MÚSICA EN VIVO"))
                    .check(ViewAssertions.matches(isDisplayed()));
        }
    }

    @Test
    public void footballNavigationShowsMatchEvents() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Espresso.onView(ViewMatchers.withText(containsString("Fútbol en vivo"))).perform(ViewActions.click());
            Espresso.onView(ViewMatchers.withText(containsString("CANALES DE FÚTBOL")))
                    .check(ViewAssertions.matches(isDisplayed()));
        }
    }
}
