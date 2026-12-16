import { InteropSuite } from '../../../redux/slices/build/types';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { valueClassName } from '../../../styles/build';

export const SuiteData = () => (
  <div data-testid="test-records">
    <MemoryTable<InteropSuite>
      id="interop records"
      help={true}
      selectors={{
        fetching: state => state.build.interop.fetching,
        error: state => state.build.interop.error,
        data: state => state.build.interop.data[state.build.interop.selected].Suites,
      }}
      columns={builder =>
        builder
          .STRING({ field: 'Name' })
          .INTEGER({ field: 'Passed' })
          .INTEGER({ field: 'Failed' })
          .INTEGER({ field: 'Pending' })
          .INTEGER({ field: 'TotalTests' })
          .STRING({
            field: 'Result',
            render: row => <div className={valueClassName(row.Result)}>{row.Result}</div>,
          })
      }
    />
  </div>
);
