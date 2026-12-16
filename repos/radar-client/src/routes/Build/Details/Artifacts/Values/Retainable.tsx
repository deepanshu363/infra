import { Cell } from '../../../Common/Cell';
import { useAppSelector } from '../../../../../hooks/useSelector';

export const Retainable = () => {
  const value = useAppSelector(state => {
    if (state.build.record.data.RetainPermanently) {
      return 'N/A';
    } else if (state.build.record.data.isRetainable) {
      return 'Yes';
    } else {
      return 'No';
    }
  });
  return (
    <Cell title="Can be retained" help="Whether this build can be marked for permanent retention">
      {value}
    </Cell>
  );
};
