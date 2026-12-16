import { Artifactory } from './Tables/Artifactory';
import { ConfluenceLink } from '../../Common/ConfluenceLink';
import { Downstream } from './Tables/Downstream';
import { Ecm } from './Tables/Ecm';
import { Git } from './Tables/Git';
import { Toggles } from './Toggles';
import { Upstream } from './Tables/Upstream';
import { WithDependencies } from './WithDependencies';
import { WithLoading } from '../../Utility/WithLoading';
import { Graph } from './Graph';

export const Dependencies = () => (
  <div>
    <WithLoading
      what="dependencies"
      selector={state => state.build.dependencies.fetching}
      error={state => state.build.dependencies.error}
    >
      <WithDependencies>
        <Toggles />
        <Upstream />
        <Downstream />
        <Artifactory />
        <Ecm />
        <Git />
        <Graph />
      </WithDependencies>
    </WithLoading>
    <div style={{ textAlign: 'right', margin: '0 15px 20px 15px' }}>
      <ConfluenceLink icon url="DEPENDENCIES">
        View dependencies documentation
      </ConfluenceLink>
    </div>
  </div>
);
