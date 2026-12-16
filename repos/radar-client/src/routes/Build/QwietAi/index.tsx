import { Kpi } from '../Common/Kpi';
import { Scans } from './Scans';
import { WithLoading } from '../../Utility/WithLoading';

export const QwietAi = () => (
  <div>
    <WithLoading
      what="qwiet ai scans"
      selector={state => state.build.qwietAi.fetching}
      error={state => state.build.qwietAi.error}
    >
      <Scans />
    </WithLoading>
    <Kpi />
  </div>
);
