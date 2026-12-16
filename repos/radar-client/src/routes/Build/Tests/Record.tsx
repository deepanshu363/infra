import { RecordData } from './RecordData';
import { SuiteData } from './SuiteData';
import { ShowIf } from '../../Utility/Show';

export const Record = () => {
  return (
    <ShowIf value={state => Boolean(state.build.tests.data[state.build.tests.selected])}>
      <RecordData />
      <SuiteData />
    </ShowIf>
  );
};
