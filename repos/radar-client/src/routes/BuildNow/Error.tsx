import { Message } from '../Common/Message';
import { oops } from '../../utilities/messages';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * Displays the error that occurred while triggering a job
 */
export const Error = () => {
  const error = useAppSelector(state => state.buildNow.error);
  return (
    <Message variant="danger" style={{ margin: 20 }}>
      <p>{oops('job', 'triggering')}</p>
      <small>{error}</small>
    </Message>
  );
};
