import { ButtonWithLoading } from '../../../Common/ButtonWithLoading';
import { useFormContext } from '../../../Common/Form/hooks/useFormContext';

export const SubmitProvisionForm = () => {
  const { requestSubmit } = useFormContext();
  return (
    <ButtonWithLoading id="ok" disabled={state => state.servers.managing} onClick={requestSubmit}>
      OK
    </ButtonWithLoading>
  );
};
