import { useAppSelector } from '../../../hooks/useSelector';
import { ButtonWithLoading } from '../../Common/ButtonWithLoading';
import { useFormContext } from '../../Common/Form/hooks/useFormContext';

/**
 * Displays the `OK` button in the footer of the permission group modal dialog
 */
export const SubmitPermissionGroupForm = () => {
  const { requestSubmit } = useFormContext();
  const restricted = useAppSelector(state => state.permissions.form.restricted);
  if (restricted) {
    return null;
  }
  return (
    <ButtonWithLoading
      id="ok"
      onClick={() => requestSubmit()}
      disabled={state => state.permissions.managing}
    >
      OK
    </ButtonWithLoading>
  );
};
