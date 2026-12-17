/*
* Copyright 2026 Jenkins project contributors
*
* Licensed under the Apache License, Version 2.0 (the "License");
* you may not use this file except in compliance with the License.
* You may obtain a copy of the License at
*
*    http://www.apache.org/licenses/LICENSE-2.0
*
* Unless required by applicable law or agreed to in writing, software
* distributed under the License is distributed on an "AS IS" BASIS,
* WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
* See the License for the specific language governing permissions and
* limitations under the License.
*/
package hudson.plugins.robot;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.matrix.MatrixBuild;
import java.util.Collection;
import jenkins.model.Tab;
import jenkins.model.TransientActionFactory;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;

/**
 * The tab of the new build page that shows the {@link AggregatedRobotAction} of a matrix build, like the
 * {@link RobotBuildAction} of other builds. The pages of the results are still served by the action at its URL;
 * the tab's {@code widget.jelly} shows the summary as a card on the Overview.
 */
@Restricted(NoExternalUse.class)
public final class AggregatedRobotTab extends Tab {

	private final AggregatedRobotAction action;

	AggregatedRobotTab(MatrixBuild build, AggregatedRobotAction action) {
		super(build);
		this.action = action;
	}

	public AggregatedRobotAction getAction() {
		return action;
	}

	@Override
	public String getIconFileName() {
		return action.getIconFileName();
	}

	@Override
	public String getDisplayName() {
		return action.getDisplayName();
	}

	@Override
	public String getUrlName() {
		return action.getUrlName();
	}

	@Extension
	public static final class Factory extends TransientActionFactory<MatrixBuild> {
		@Override
		public Class<MatrixBuild> type() {
			return MatrixBuild.class;
		}

		@Override
		public Class<AggregatedRobotTab> actionType() {
			return AggregatedRobotTab.class;
		}

		@NonNull
		@Override
		public Collection<AggregatedRobotTab> createFor(@NonNull MatrixBuild target) {
			return target.getActions(AggregatedRobotAction.class).stream()
					.filter(action -> action.getResult() != null)
					.map(action -> new AggregatedRobotTab(target, action))
					.toList();
		}
	}
}
