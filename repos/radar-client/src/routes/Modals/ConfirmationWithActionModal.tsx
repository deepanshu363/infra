import Loading from '../Common/Loading';
import { ButtonWithLoading } from '../Common/ButtonWithLoading';
import { Modal } from '../Common/Modal/Modal';
import { ReactNode } from 'react';
import { RootState } from '../../redux/store';
import { ShowIf, ShowUnless } from '../Utility/Show';
import { useAppSelector } from '../../hooks/useSelector';

export type ConfirmationWithActionModalProps = {
  title: string;
  message: ReactNode;
  action: () => void;
  loading: (state: RootState) => boolean;
};

/**
 * This is a confirmation modal that handles an action.
 *
 * Useful if you want the user to confirm that they want to delete
 * something and handle the deletion directly inside the modal.
 * If you want to handle the action in the parent component,
 * you should use the ConfirmationModal class.
 *
 * @param props The component props
 * @param props.action The method to invoke when user clicks the 'OK' button
 * @param props.title The title to display in the header of the modal
 * @param props.message The prompt to display in the body of the modal
 * @param props.loading The state selector to use to determine whether the action is being performed
 */
export const ConfirmationWithActionModal = () => {
  const props = useAppSelector(state => state.modals.confirmationWithAction);
  if (!props) {
    return null;
  }
  return (
    <Modal
      disabled={props.loading}
      title={props.title}
      submit={
        <ButtonWithLoading id="ok" onClick={props.action} disabled={props.loading}>
          OK
        </ButtonWithLoading>
      }
    >
      <ShowIf value={props.loading}>
        <Loading />
      </ShowIf>
      <ShowUnless value={props.loading}>{props.message}</ShowUnless>
    </Modal>
  );
};
