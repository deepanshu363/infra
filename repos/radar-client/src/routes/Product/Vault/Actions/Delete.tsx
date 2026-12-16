import { Button } from 'react-bootstrap';
import { Credential } from '../../../../redux/slices/vault/types';
import { DELETE_CREDENTIAL } from '../../../../redux/slices/vault';
import { MdDelete } from 'react-icons/md';
import { SHOW_CONFIRMATION_WITH_ACTION_MODAL } from '../../../../redux/slices/modals';
import { useDispatch } from 'react-redux';

type WithCredentialProps = {
  credential: Credential;
};

/**
 * Button that shows the delete credential confirmation modal
 */
export const Delete = ({ credential }: WithCredentialProps) => {
  const dispatch = useDispatch();
  if (!credential.Available) {
    return null;
  }
  return (
    <Button
      aria-label="delete"
      variant="danger"
      size="sm"
      style={{ margin: -5 }}
      onClick={() =>
        dispatch(
          SHOW_CONFIRMATION_WITH_ACTION_MODAL({
            action: () => dispatch(DELETE_CREDENTIAL(credential)),
            loading: state => state.vault.managing,
            message: (
              <>
                You are about to delete credential <code>{credential.Id}</code>.
              </>
            ),
            title: 'Delete credential',
          }),
        )
      }
    >
      <MdDelete />
    </Button>
  );
};
