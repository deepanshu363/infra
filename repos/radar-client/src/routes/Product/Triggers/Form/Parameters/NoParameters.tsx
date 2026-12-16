import { Message } from '../../../../Common/Message';
import { selectAvailableParameters } from '../../../../../redux/slices/triggers/helpers';
import { useAppSelector } from '../../../../../hooks/useSelector';

/**
 * Displays a message when no parameters are available.
 */
export const NoParameters = () => {
  const noParameters = useAppSelector(state => state.triggers.trigger.Parameters.length === 0);
  const availableParameters = useAppSelector(state => selectAvailableParameters(state).length > 0);
  let message = null;
  if (availableParameters) {
    message = (
      <>
        Click the <code>Add parameter</code> button below.
      </>
    );
  }
  if (noParameters) {
    return (
      <Message variant="info" style={{ margin: 0 }}>
        There are no parameters to display. {message}
      </Message>
    );
  } else {
    return null;
  }
};
