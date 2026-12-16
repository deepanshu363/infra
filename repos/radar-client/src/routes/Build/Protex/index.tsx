import { Kpi } from '../Common/Kpi';
import { NoScans } from './NoScans';
import { Scans } from './Scans';
import { WithLoading } from '../../Utility/WithLoading';

export const Protex = () => (
  <div>
    <WithLoading
      what="protex"
      selector={state => state.build.protex.fetching}
      error={state => state.build.protex.error}
    >
      <NoScans />
      <Scans />
    </WithLoading>
    <Kpi />
  </div>
);
