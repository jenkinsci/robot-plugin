package hudson.plugins.robot;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;

import edu.hm.hafner.echarts.ChartModelConfiguration;
import hudson.ExtensionList;
import hudson.Launcher;
import hudson.model.AbstractBuild;
import hudson.model.BuildListener;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.plugins.robot.model.RobotResult;
import io.jenkins.plugins.metrics.model.TrendChartDefinition;
import io.jenkins.plugins.metrics.model.TrendChartProvider;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.TestBuilder;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

/**
 * Robot results are test results, so the Tests chart of the metrics-aggregation plugin shows their trend in the
 * Trends tab of a build.
 */
@WithJenkins
class RobotTrendTest {

    private JenkinsRule j;

    @BeforeEach
    void setUp(JenkinsRule rule) {
        j = rule;
    }

    @Test
    void buildWithoutResultsHasNoTrend() throws Exception {
        FreeStyleBuild build = j.buildAndAssertSuccess(j.createFreeStyleProject());
        assertThat(charts(build), is(empty()));
    }

    @Test
    void trendsTabShowsRobotResults() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new CopyOutput());
        project.getPublishersList().add(new RobotPublisher(null, ".", "output.xml", false, "report.html", "log.html",
                0, 0, false, "", false, "", false));
        j.buildAndAssertSuccess(project);
        j.buildAndAssertSuccess(project);
        FreeStyleBuild build = j.buildAndAssertSuccess(project);

        RobotBuildAction action = build.getAction(RobotBuildAction.class);
        RobotResult result = action.getResult();
        assertThat(action.getSkipCount(), greaterThan(0));
        assertThat(action.getSkipCount(), is((int) result.getOverallSkipped()));

        List<TrendChartDefinition> charts = charts(build);
        assertThat(charts, hasSize(1));
        TrendChartDefinition chart = charts.get(0);
        assertThat(chart.getUrl(), is(Optional.of("robot")));

        String model = chart.createModel(new ChartModelConfiguration());
        assertThat(model, containsString("\"buildNumbers\":[1,2,3]"));
        int passed = result.getPassed();
        int skipped = action.getSkipCount();
        int failed = result.getFailed();
        assertThat(model, containsString("\"data\":[" + passed + "," + passed + "," + passed + "]"));
        assertThat(model, containsString("\"data\":[" + skipped + "," + skipped + "," + skipped + "]"));
        assertThat(model, containsString("\"data\":[" + failed + "," + failed + "," + failed + "]"));
    }

    private static List<TrendChartDefinition> charts(FreeStyleBuild build) {
        return ExtensionList.lookup(TrendChartProvider.class).stream()
                .flatMap(provider -> provider.createCharts(build).stream())
                .filter(TrendChartDefinition::isVisibleByDefault)
                .toList();
    }

    private static final class CopyOutput extends TestBuilder {
        @Override
        public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                throws java.io.IOException, InterruptedException {
            build.getWorkspace()
                    .child("output.xml")
                    .copyFrom(RobotTrendTest.class.getResource("robot4_output.xml"));
            return true;
        }
    }
}
