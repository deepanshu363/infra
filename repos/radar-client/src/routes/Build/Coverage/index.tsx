import { Kpi } from '../Common/Kpi';
import { Scans } from './Scans';
import { WithLoading } from '../../Utility/WithLoading';
import { NoScans } from './NoScans';

export const Coverage = () => (
  <div>
    <WithLoading
      what="coverage"
      selector={state => state.build.coverage.fetching}
      error={state => state.build.coverage.error}
    >
      <NoScans />
      <Scans />
    </WithLoading>
    <Kpi />
  </div>
);
