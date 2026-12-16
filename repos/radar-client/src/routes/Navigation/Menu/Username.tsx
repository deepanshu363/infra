import AnimatedEllipses from '../../Common/AnimatedEllipses';
import { useAppSelector } from '../../../hooks/useSelector';

/**
 * Displays the username of the currently logged-in user
 */
export const Username = () => {
  const fetching = useAppSelector(state => state.user.fetchingUsername);
  const username = useAppSelector(state => state.user.username);
  if (fetching) {
    return <AnimatedEllipses />;
  } else {
    return <em>{username}</em>;
  }
};
