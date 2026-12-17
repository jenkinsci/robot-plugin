package hudson.plugins.robot;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import hudson.Launcher;
import hudson.matrix.AxisList;
import hudson.matrix.MatrixBuild;
import hudson.matrix.MatrixProject;
import hudson.matrix.TextAxis;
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
 * and not in the "Legacy" card. The aggregated results of a matrix build are a tab and card of their own.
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
    void newBuildPageShowsTrendInCardOfTab() throws Exception {
        FreeStyleBuild first = buildWithResults();
        RobotBuildAction action = first.getAction(RobotBuildAction.class);
        assumeTrue(action.isTab(), "the JUnit plugin shows test results as tabs");

        try (JenkinsRule.WebClient wc = webClient("alice")) {
            HtmlPage page = wc.goTo(first.getUrl());
            List<DomNode> cards = cards(page, action.getDisplayName());
            assertThat(cards, hasSize(1));
            // a trend needs two results
            assertThat(cards.get(0).querySelectorAll(".echarts-card-trend"), empty());

            FreeStyleBuild second = j.buildAndAssertSuccess(first.getParent());
            page = wc.goTo(second.getUrl());
            cards = cards(page, action.getDisplayName());
            assertThat(cards.get(0).querySelectorAll(".echarts-card-trend"), hasSize(1));
            assertThat(second.getAction(RobotBuildAction.class).getRobotTrendChart()
                    .getConfigurableBuildTrendModel("{}"), containsString("\"domainAxisLabels\":[\"#1\",\"#2\"]"));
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

    @Test
    void newBuildPageShowsAggregatedSummaryInCardOfTab() throws Exception {
        MatrixBuild b = matrixBuildWithResults();
        assertThat(b.getAction(AggregatedRobotAction.class), notNullValue());

        try (JenkinsRule.WebClient wc = webClient("alice")) {
            HtmlPage page = wc.goTo(b.getUrl());
            List<DomNode> cards = cards(page, "Robot Results");
            assertThat(cards, hasSize(1));
            assertThat(cards.get(0).querySelectorAll("#robot-summary-table"), hasSize(1));
            for (DomNode card : cards(page, "Legacy")) {
                assertThat(card.getTextContent(), not(containsString("Robot Test Summary")));
            }
            assertThat(page.querySelectorAll("#robot-summary-table"), hasSize(1));
            assertThat(page.querySelector(".app-build-bar__tabs a[href$='/robot']"), notNullValue());
        }
    }

    @Test
    void classicBuildPageShowsAggregatedSummary() throws Exception {
        MatrixBuild b = matrixBuildWithResults();

        try (JenkinsRule.WebClient wc = webClient("classic")) {
            HtmlPage page = wc.goTo(b.getUrl());
            assertThat(page.asNormalizedText(), containsString("Robot Test Summary"));
            assertThat(page.querySelectorAll("#robot-summary-table"), hasSize(1));
            assertThat(cards(page, "Robot Results"), empty());
        }
    }

    private MatrixBuild matrixBuildWithResults() throws Exception {
        MatrixProject p = j.createProject(MatrixProject.class);
        p.setAxes(new AxisList(new TextAxis("X", "a", "b")));
        p.getBuildersList().add(new CopyOutput());
        p.getPublishersList().add(publisher());
        return j.buildAndAssertSuccess(p);
    }

    private static RobotPublisher publisher() {
        return new RobotPublisher(null, ".", "output.xml", false, "report.html", "log.html",
                0, 0, false, "", false, "", false);
    }

    private static final class CopyOutput extends TestBuilder {
        @Override
        public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                throws java.io.IOException, InterruptedException {
            build.getWorkspace()
                    .child("output.xml")
                    .copyFrom(RobotBuildPageTest.class.getResource("low_failure_output.xml"));
            return true;
        }
    }

    private FreeStyleBuild buildWithResults() throws Exception {
        FreeStyleProject p = j.createFreeStyleProject();
        p.getBuildersList().add(new CopyOutput());
        p.getPublishersList().add(publisher());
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
