import { Kpi } from '../Common/Kpi';
import { NoResults } from './NoResults';
import { Record } from './Record';
import { Records } from './Records';
import { Summary } from './Summary';
import { WithLoading } from '../../Utility/WithLoading';

export const Tests = () => (
  <div>
    <WithLoading
      what="tests"
      selector={state => state.build.tests.fetching}
      error={state => state.build.tests.error}
    >
      <Summary />
      <Records />
      <Record />
      <NoResults />
    </WithLoading>
    <Kpi />
  </div>
);
