import { Cell } from '../Common/Cell';
import { Grid } from '../Common/Grid';
import { SelectItem } from '../Common/SelectItem';
import { SET_SELECTED_TESTS_RECORD } from '../../../redux/slices/build';
import { TestRecord } from '../../../redux/slices/build/types';
import { useAppSelector } from '../../../hooks/useSelector';

export const Records = () => {
  const suites = useAppSelector(state => state.build.tests.data.length);
  if (suites < 2) {
    return null;
  }
  return (
    <Grid style={{ margin: 0 }}>
      <Cell
        title="Select test record"
        help="Selecting a record will display the suite data for it below"
      >
        <SelectItem<TestRecord>
          id="test records"
          values={state => state.build.tests.data}
          label={i => i.TestType}
          selector={state => String(state.build.tests.selected)}
          set={SET_SELECTED_TESTS_RECORD}
        />
      </Cell>
    </Grid>
  );
};
