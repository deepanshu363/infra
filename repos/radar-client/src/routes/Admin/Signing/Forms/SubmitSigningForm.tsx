import { Api } from '../../../../redux/helpers/types';
import { ButtonWithLoading } from '../../../Common/ButtonWithLoading';
import { IfAllowed } from '../../../Auth/IfAllowed';
import { useFormContext } from '../../../Common/Form/hooks/useFormContext';

type SubmitDockerFormProps = {
  api: Api;
};

/**
 * Displays the `OK` button in the footer of the modal dialog for editing signing forms.
 *
 * @param props The component props
 * @param props.api The api that will be invoked
 */
export const SubmitSigningForm = ({ api }: SubmitDockerFormProps) => {
  const { requestSubmit } = useFormContext();
  return (
    <IfAllowed api={api}>
      <ButtonWithLoading id="ok" onClick={requestSubmit} disabled={state => state.signing.managing}>
        OK
      </ButtonWithLoading>
    </IfAllowed>
  );
};
