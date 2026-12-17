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

    @Test public void appLaunchesAndShowsMainInterface() {
        onView(withText("▶  CHENTE TV")).check(matches(isDisplayed()));
        onView(withText("CANALES DISPONIBLES")).check(matches(isDisplayed()));
    }

    @Test public void favoritesNavigationShowsEmptyState() {
        onView(withText("★  Favoritos")).perform(click());
        onView(withText(containsString("Todavía no tienes canales favoritos.")))
            .check(matches(isDisplayed()));
    }

    @Test public void adultSectionRequiresParentalPin() {
        onView(withText("🔒  Adultos 18+")).perform(click());
        onView(withText("Crear PIN parental")).check(matches(isDisplayed()));
        onView(withText("Cancelar")).perform(click());
    }

    @Test public void providerSettingsDialogOpens() {
        onView(withText("⚙  Mi proveedor")).perform(click());
        onView(withText("Conectar proveedor Xtream")).check(matches(isDisplayed()));
        onView(withText("Cancelar")).perform(click());
    }
}
