import { Kpi } from '../Common/Kpi';
import { NoScans } from './NoScans';
import { Scan } from './Scan';
import { Scans } from './Scans';
import { WithLoading } from '../../Utility/WithLoading';

export const Coverity = () => (
  <div>
    <WithLoading
      what="coverity"
      selector={state => state.build.coverity.fetching}
      error={state => state.build.coverity.error}
    >
      <NoScans />
      <Scans />
      <Scan />
    </WithLoading>
    <Kpi />
  </div>
);
