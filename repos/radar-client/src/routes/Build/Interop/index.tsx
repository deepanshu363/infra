import { Kpi } from '../Common/Kpi';
import { NoResults } from './NoResults';
import { Record } from './Record';
import { Records } from './Records';
import { Summary } from './Summary';
import { WithLoading } from '../../Utility/WithLoading';

export const Interop = () => (
  <div>
    <WithLoading
      what="interop"
      selector={state => state.build.interop.fetching}
      error={state => state.build.interop.error}
    >
      <Summary />
      <Records />
      <Record />
      <NoResults />
    </WithLoading>
    <Kpi />
  </div>
);
