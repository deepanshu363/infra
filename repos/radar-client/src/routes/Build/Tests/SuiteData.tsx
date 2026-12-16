import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { SHOW_TEST_SUITE_DETAILS_MODAL } from '../../../redux/slices/modals';
import { TestSuite } from '../../../redux/slices/build/types';
import { valueClassName } from '../../../styles/build';

export const SuiteData = () => {
  const action = (suite: TestSuite) => SHOW_TEST_SUITE_DETAILS_MODAL({ suite });
  return (
    <div data-testid="test-records">
      <MemoryTable<TestSuite>
        id="test records"
        help={true}
        selectors={{
          fetching: state => state.build.tests.fetching,
          error: state => state.build.tests.error,
          data: state => state.build.tests.data[state.build.tests.selected].TestSuites,
        }}
        columns={builder =>
          builder
            .STRING({ field: 'TestSuiteName', human: 'Name', action })
            .INTEGER({ field: 'Passed', action })
            .INTEGER({ field: 'Failed', action })
            .INTEGER({ field: 'Pending', action })
            .INTEGER({ field: 'Skipped', action })
            .INTEGER({ field: 'TotalTests', action })
            .STRING({
              field: 'Result',
              render: row => <div className={valueClassName(row.Result)}>{row.Result}</div>,
              action,
            })
        }
      />
    </div>
  );
};
