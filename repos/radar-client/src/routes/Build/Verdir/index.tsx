import { Failures } from './Failures';
import { Kpi } from '../Common/Kpi';
import { NoResults } from './NoResults';
import { Summary } from './Summary';
import { WithLoading } from '../../Utility/WithLoading';

export const Verdir = () => (
  <div>
    <WithLoading
      what="verdir"
      selector={state => state.build.verdir.fetching}
      error={state => state.build.verdir.error}
    >
      <Summary />
      <Failures />
      <NoResults />
    </WithLoading>
    <Kpi />
  </div>
);
