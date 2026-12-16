import { ButtonWithLoading } from '../../Common/ButtonWithLoading';
import { useFormContext } from '../../Common/Form/hooks/useFormContext';

export const Submit = () => {
  const { requestSubmit } = useFormContext();
  return (
    <div className="d-grid gap-2" style={{ marginTop: 15 }}>
      <ButtonWithLoading
        id="ok"
        className="btn-block"
        onClick={requestSubmit}
        disabled={state => state.user.signInForm.managing}
      >
        Sign in
      </ButtonWithLoading>
    </div>
  );
};
