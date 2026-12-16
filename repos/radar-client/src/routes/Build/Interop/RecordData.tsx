import { Cell } from '../Common/Cell';
import { Grid } from '../Common/Grid';
import { Link } from '../Common/Link';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { valueClassName } from '../../../styles/build';

export const RecordData = () => {
  const selected = (state: RootState) => state.build.interop.data[state.build.interop.selected];
  const architecture = useAppSelector(state => selected(state).Architecture);
  const platform = useAppSelector(state => selected(state).Platform);
  const result = useAppSelector(state => selected(state).Result);
  const url = useAppSelector(state => selected(state).URL);
  return (
    <Grid>
      <Cell title="Result">
        <div className={valueClassName(result)}>{result}</div>
      </Cell>
      <Cell title="URL">
        <Link href={url} />
      </Cell>
      <Cell title="Architecture">{architecture}</Cell>
      <Cell title="Platform">{platform}</Cell>
    </Grid>
  );
};
