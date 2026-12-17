package hudson.plugins.robot;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import hudson.Launcher;
import hudson.model.AbstractBuild;
import hudson.model.BuildListener;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.User;
import java.util.List;
import java.util.Map;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.htmlunit.html.DomNode;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.TestBuilder;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

/**
 * The summary of the robot results on the build page. Where the {@link RobotBuildAction} is a tab of the new build
 * page (with a JUnit plugin whose test result actions are tabs), the summary is the card of that tab on the Overview,
 * and not in the "Legacy" card.
 */
@WithJenkins
class RobotBuildPageTest {

    private JenkinsRule j;

    @BeforeEach
    void setUp(JenkinsRule rule) throws Exception {
        j = rule;
        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        User.getById("classic", true);
        User.getById("alice", true)
                .addProperty(new UserExperimentalFlagsProperty(Map.of("new-build-page.flag", "true")));
    }

    @Test
    void newBuildPageShowsSummaryInCardOfTab() throws Exception {
        FreeStyleBuild b = buildWithResults();
        RobotBuildAction action = b.getAction(RobotBuildAction.class);
        assumeTrue(action.isTab(), "the JUnit plugin shows test results as tabs");

        try (JenkinsRule.WebClient wc = webClient("alice")) {
            HtmlPage page = wc.goTo(b.getUrl());
            List<DomNode> cards = cards(page, action.getDisplayName());
            assertThat(cards, hasSize(1));
            assertThat(cards.get(0).querySelectorAll("#robot-summary-table"), hasSize(1));
            assertThat(cards.get(0).getTextContent(), containsString("Browse results"));
            for (DomNode card : cards(page, "Legacy")) {
                assertThat(card.getTextContent(), not(containsString("Robot Test Summary")));
            }
            assertThat(page.querySelectorAll("#robot-summary-table"), hasSize(1));
        }
    }

    @Test
    void newBuildPageShowsSummaryWithoutTab() throws Exception {
        FreeStyleBuild b = buildWithResults();
        assumeFalse(b.getAction(RobotBuildAction.class).isTab(), "the JUnit plugin shows test results as tabs");

        try (JenkinsRule.WebClient wc = webClient("alice")) {
            HtmlPage page = wc.goTo(b.getUrl());
            assertThat(page.asNormalizedText(), containsString("Robot Test Summary"));
            assertThat(page.querySelectorAll("#robot-summary-table"), hasSize(1));
        }
    }

    @Test
    void classicBuildPageShowsSummary() throws Exception {
        FreeStyleBuild b = buildWithResults();

        try (JenkinsRule.WebClient wc = webClient("classic")) {
            HtmlPage page = wc.goTo(b.getUrl());
            assertThat(page.asNormalizedText(), containsString("Robot Test Summary"));
            assertThat(page.querySelectorAll("#robot-summary-table"), hasSize(1));
            assertThat(cards(page, "Robot Results"), empty());
        }
    }

    private FreeStyleBuild buildWithResults() throws Exception {
        FreeStyleProject p = j.createFreeStyleProject();
        p.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws java.io.IOException, InterruptedException {
                build.getWorkspace()
                        .child("output.xml")
                        .copyFrom(RobotBuildPageTest.class.getResource("low_failure_output.xml"));
                return true;
            }
        });
        p.getPublishersList().add(new RobotPublisher(null, ".", "output.xml", false, "report.html", "log.html",
                0, 0, false, "", false, "", false));
        return j.buildAndAssertSuccess(p);
    }

    private JenkinsRule.WebClient webClient(String user) throws Exception {
        return j.createWebClient().withJavaScriptEnabled(false).login(user);
    }

    private static List<DomNode> cards(HtmlPage page, String title) {
        return page.querySelectorAll(".jenkins-card").stream()
                .filter(card -> card.querySelector(".jenkins-card__title").getTextContent().strip().equals(title))
                .toList();
    }
}
