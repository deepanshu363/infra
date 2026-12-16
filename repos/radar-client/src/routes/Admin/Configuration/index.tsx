import { Values } from './Values';
import { Groups } from './Groups';
import { useAppSelector } from '../../../hooks/useSelector';

export const Configuration = () => {
  const type = useAppSelector(state => state.buildConfiguration.type);
  if (type === 'Value') {
    return <Values />;
  } else {
    return <Groups />;
  }
};
