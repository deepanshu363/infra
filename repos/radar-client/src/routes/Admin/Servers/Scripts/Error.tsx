import { Message } from '../../../Common/Message';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * The error message to display when the execution of a script has failed
 */
export const Error = () => {
  const error = useAppSelector(state => state.scripts.results.error);
  return (
    <Message variant="danger">
      <p>An error occurred while executing the selected script.</p>
      <small>{error}</small>
    </Message>
  );
};
