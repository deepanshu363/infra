import { Chart } from '../Common/Chart';
import { DumbTable } from '../../Common/DumbTable/DumbTable';
import { FaChartPie } from 'react-icons/fa';
import { Mono } from '../../Utility/Mono';
import { SET_SELECTED_INTEROP_CHART } from '../../../redux/slices/build';
import { ShowIf } from '../../Utility/Show';
import { TestSummary } from '../../../redux/slices/build/types';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithHover } from '../../Utility/WithHover';

export const Summary = () => {
  const results = useAppSelector(
    state =>
      Boolean(state.build.report.data.InterTestOpResult) || state.build.interop.data.length > 0,
  );
  if (!results) {
    return null;
  } else {
    return (
      <div
        data-testid="test-summary"
        style={{ display: 'flex', overflowX: 'auto', marginBottom: 20 }}
      >
        <DumbTable<TestSummary>
          action={row => SET_SELECTED_INTEROP_CHART(row.Type)}
          data={state => state.build.interop.summary}
          fetching={state => state.build.interop.fetching}
          error={state => state.build.interop.error}
          item="summary"
          columns={[
            {
              name: 'Name',
              selector: row => (
                <>
                  Test {row.Type}{' '}
                  <ShowIf value={state => state.build.interop.chart === row.Type}>
                    <FaChartPie className="text-primary" />
                  </ShowIf>
                </>
              ),
            },
            { name: 'Passed', selector: row => <Mono>{row.Passed}</Mono> },
            { name: 'Pending', selector: row => <Mono>{row.Pending}</Mono> },
            { name: 'Failed', selector: row => <Mono>{row.Failed}</Mono> },
            { name: 'Total', selector: row => <Mono>{row.TotalTests}</Mono> },
          ]}
          marginBottom={0}
        />
        <div style={{ width: 300 }}>
          <WithHover
            style={{ left: undefined, right: 30, width: 300 }}
            triggerStyle={{ position: 'absolute', right: 0, zIndex: 1, margin: '5px 8px' }}
          >
            Click a table row to display the data in the chart
          </WithHover>
          <Chart
            name={state => state.build.interop.chart}
            data={state =>
              state.build.interop.summary.find(row => row.Type === state.build.interop.chart)
            }
          />
        </div>
      </div>
    );
  }
};
