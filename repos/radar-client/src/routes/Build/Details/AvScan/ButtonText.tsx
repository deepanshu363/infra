import AnimatedEllipses from '../../../Common/AnimatedEllipses';
import { useAppSelector } from '../../../../hooks/useSelector';

export const ButtonText = () => {
  const managing = useAppSelector(state => state.build.reschedulingAvScan);
  if (managing) {
    return <AnimatedEllipses />;
  } else {
    return <>Re-schedule scan</>;
  }
};
