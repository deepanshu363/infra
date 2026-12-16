import AnimatedEllipses from '../../../Common/AnimatedEllipses';
import { useAppSelector } from '../../../../hooks/useSelector';

export const ButtonText = () => {
  const managing = useAppSelector(state => state.build.retainingBuild);
  if (managing) {
    return <AnimatedEllipses />;
  } else {
    return <>Retain permanently</>;
  }
};
