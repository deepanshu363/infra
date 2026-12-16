import { ButtonWithLoading } from '../../../Common/ButtonWithLoading';
import { CREATE_CREDENTIAL_API } from '../../../../redux/epics/vault/createCredentialEpic';
import { EditModalProps } from '../../../Modals/types';
import { IfAllowed } from '../../../Auth/IfAllowed';
import { UPDATE_CREDENTIAL_API } from '../../../../redux/epics/vault/updateCredentialEpic';
import { useFormContext } from '../../../Common/Form/hooks/useFormContext';

/**
 * Displays the `OK` button in the footer of the credential modal dialog
 */
export const SubmitCredentialForm = ({ operation }: EditModalProps) => {
  const { requestSubmit } = useFormContext();
  const api = operation === 'create' ? CREATE_CREDENTIAL_API : UPDATE_CREDENTIAL_API;
  return (
    <IfAllowed api={api} productId={state => state.product.id}>
      <ButtonWithLoading id="ok" onClick={requestSubmit} disabled={state => state.vault.managing}>
        OK
      </ButtonWithLoading>
    </IfAllowed>
  );
};
