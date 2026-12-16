import { Cell } from '../Common/Cell';
import { Grid } from '../Common/Grid';
import { InteropRecord } from '../../../redux/slices/build/types';
import { SelectItem } from '../Common/SelectItem';
import { SET_SELECTED_INTEROP_RECORD } from '../../../redux/slices/build';
import { useAppSelector } from '../../../hooks/useSelector';

export const Records = () => {
  const suites = useAppSelector(state => state.build.interop.data.length);
  if (suites < 2) {
    return null;
  }
  return (
    <Grid style={{ margin: 0 }}>
      <Cell
        title="Select test record"
        help="Selecting a record will display the suite data for it below"
      >
        <SelectItem<InteropRecord>
          id="interop records"
          values={state => state.build.interop.data}
          label={i => i.Type}
          selector={state => String(state.build.interop.selected)}
          set={SET_SELECTED_INTEROP_RECORD}
        />
      </Cell>
    </Grid>
  );
};
