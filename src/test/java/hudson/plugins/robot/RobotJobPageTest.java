package hudson.plugins.robot;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import hudson.Launcher;
import hudson.model.AbstractBuild;
import hudson.model.BuildListener;
import hudson.model.FreeStyleProject;
import hudson.model.User;
import java.util.Map;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.TestBuilder;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

/**
 * The robot results on the job page. The new job page leaves out the summary of the latest results, which the build
 * page shows. With the new job page and the new build page, the job page has no trend either: the card of the robot
 * results on the build page shows it.
 */
@WithJenkins
class RobotJobPageTest {

    private JenkinsRule j;

    private FreeStyleProject project;

    @BeforeEach
    void setUp(JenkinsRule rule) throws Exception {
        j = rule;
        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        User.getById("classic", true);
        User.getById("newjob", true)
                .addProperty(new UserExperimentalFlagsProperty(Map.of("new-job-page.flag", "true")));
        User.getById("alice", true)
                .addProperty(new UserExperimentalFlagsProperty(
                        Map.of("new-job-page.flag", "true", "new-build-page.flag", "true")));
        project = j.createFreeStyleProject("p");
        project.getBuildersList().add(new CopyOutput());
        project.getPublishersList().add(new RobotPublisher(null, ".", "output.xml", false, "report.html", "log.html",
                0, 0, false, "", false, "", false));
        j.buildAndAssertSuccess(project);
        j.buildAndAssertSuccess(project);
    }

    @Test
    void newJobPageHasNoSummaryOfLatestResults() throws Exception {
        assertThat(jobPage("newjob"), not(containsString("robot-summary-table")));
    }

    @Test
    void classicJobPageShowsSummaryOfLatestResults() throws Exception {
        assertThat(jobPage("classic"), containsString("robot-summary-table"));
    }

    @Test
    void newJobAndBuildPagesHaveNoTrend() throws Exception {
        assumeTrue(project.getLastBuild().getAction(RobotBuildAction.class).isTab(),
                "the JUnit plugin shows test results as tabs");
        assertThat(jobPage("alice"), not(containsString("passfailgraph")));
    }

    @Test
    void newJobPageWithClassicBuildPageShowsTrend() throws Exception {
        assertThat(jobPage("newjob"), containsString("passfailgraph"));
    }

    @Test
    void classicJobPageShowsTrend() throws Exception {
        assertThat(jobPage("classic"), containsString("passfailgraph"));
    }

    private String jobPage(String user) throws Exception {
        try (JenkinsRule.WebClient wc = j.createWebClient().withJavaScriptEnabled(false).login(user)) {
            return wc.getPage(project).asXml();
        }
    }

    private static final class CopyOutput extends TestBuilder {
        @Override
        public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                throws java.io.IOException, InterruptedException {
            build.getWorkspace()
                    .child("output.xml")
                    .copyFrom(RobotJobPageTest.class.getResource("low_failure_output.xml"));
            return true;
        }
    }
}
