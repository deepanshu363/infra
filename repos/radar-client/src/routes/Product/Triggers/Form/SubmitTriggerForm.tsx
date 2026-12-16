import { ButtonWithLoading } from '../../../Common/ButtonWithLoading';
import { CREATE_TRIGGER_API } from '../../../../redux/epics/triggers/createTriggerEpic';
import { EditModalProps } from '../../../Modals/types';
import { IfAllowed } from '../../../Auth/IfAllowed';
import { UPDATE_TRIGGER_API } from '../../../../redux/epics/triggers/updateTriggerEpic';
import { useFormContext } from '../../../Common/Form/hooks/useFormContext';

/**
 * The submit button for the edit trigger form
 *
 * @param props The component props
 * @param props.operation `create` or `edit`
 */
export const SubmitTriggerForm = ({ operation }: EditModalProps) => {
  const { requestSubmit } = useFormContext();
  const api = operation === 'create' ? CREATE_TRIGGER_API : UPDATE_TRIGGER_API;
  return (
    <IfAllowed api={api} productId={state => state.product.id}>
      <ButtonWithLoading
        id="ok"
        onClick={requestSubmit}
        disabled={state => state.triggers.managing}
      >
        OK
      </ButtonWithLoading>
    </IfAllowed>
  );
};
