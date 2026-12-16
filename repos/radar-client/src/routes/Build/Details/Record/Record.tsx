import { Data } from './Data';
import { WithLoading } from '../../../Utility/WithLoading';

export const Record = () => (
  <WithLoading
    what="details"
    selector={state => state.build.record.fetching}
    error={state => state.build.record.error}
  >
    <Data />
  </WithLoading>
);
