import { EditModalProps } from '../../../Modals/types';
import { NoPermission } from '../../../Auth/NoPermission';
import { ShowIf } from '../../../Utility/Show';
import { UPDATE_TRIGGER_API } from '../../../../redux/epics/triggers/updateTriggerEpic';

/**
 * Displays the no permissions message in the edit trigger modal.
 * There is no need to display the message for the `create` operation
 * as the `New` button is hidden when a user does not have sufficient
 * permissions to create a trigger and they cannot open the modal.
 *
 * @param props The component props
 * @param props.operation `create` or `edit`
 */
export const NoEditPermission = ({ operation }: EditModalProps) => (
  <ShowIf value={operation === 'edit'}>
    <NoPermission
      item="this trigger"
      apis={[UPDATE_TRIGGER_API]}
      productId={state => state.product.id}
      style={{ marginBottom: 15 }}
    />
  </ShowIf>
);
