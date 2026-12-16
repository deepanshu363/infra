import { Cell } from '../../../Common/Cell';
import { useAppSelector } from '../../../../../hooks/useSelector';

export const Retained = () => {
  const value = useAppSelector(state => (state.build.record.data.RetainPermanently ? 'Yes' : 'No'));
  return (
    <Cell
      title="Retained permanently"
      help="Whether this build has been marked for permanent retention"
    >
      {value}
    </Cell>
  );
};
