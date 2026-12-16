import { Cell } from '../Common/Cell';
import { Coverity } from '../../../redux/slices/build/types';
import { Grid } from '../Common/Grid';
import { SelectItem } from '../Common/SelectItem';
import { SET_SELECTED_COVERITY_SCAN } from '../../../redux/slices/build';
import { useAppSelector } from '../../../hooks/useSelector';

export const Scans = () => {
  const scans = useAppSelector(state => state.build.coverity.data.length);
  if (scans < 2) {
    return null;
  }
  return (
    <Grid style={{ marginBottom: 0 }}>
      <Cell title="Total scans">{scans}</Cell>
      <Cell title="Select scan">
        <SelectItem<Coverity>
          id="coverity defects"
          values={state => state.build.coverity.data}
          label={i => i.BuildTarget}
          selector={state => String(state.build.coverity.selected)}
          set={SET_SELECTED_COVERITY_SCAN}
        />
      </Cell>
    </Grid>
  );
};
