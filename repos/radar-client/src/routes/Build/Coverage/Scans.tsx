import { Grid } from '../Common/Grid';
import { Scan } from './Scan';
import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../hooks/useSelector';

export const Scans = () => {
  const indices = useAppSelector(state => state.build.coverage.data.map((_, i) => i), shallowEqual);
  return (
    <Grid style={{ marginBottom: 0 }}>
      {indices.map(index => (
        <Scan key={index} index={index} />
      ))}
    </Grid>
  );
};
