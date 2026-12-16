import { ButtonWithLoading } from '../../../Common/ButtonWithLoading';
import { useFormContext } from '../../../Common/Form/hooks/useFormContext';

/**
 * Displays the `OK` button in the footer of the configuration modal dialog
 */
export const SubmitConfigurationForm = () => {
  const { requestSubmit } = useFormContext();
  return (
    <ButtonWithLoading
      id="ok"
      onClick={requestSubmit}
      disabled={state => state.buildConfiguration.managing}
    >
      OK
    </ButtonWithLoading>
  );
};
