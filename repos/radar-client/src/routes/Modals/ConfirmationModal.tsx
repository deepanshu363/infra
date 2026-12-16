import { Action } from '@reduxjs/toolkit';
import { Button } from 'react-bootstrap';
import { HIDE_MODAL } from '../../redux/slices/modals';
import { Modal } from '../Common/Modal/Modal';
import { ReactNode } from 'react';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export type ConfirmationModalProps = {
  title: string;
  message: ReactNode;
  callback: () => Action;
};

/**
 * Basic modal to display a confirmation OK/Cancel dialog
 *
 * @param props The component props
 * @param props.title The title of the modal
 * @param props.message The modal body
 * @param props.callback The action to dispatch when OK button is clicked
 */
export const ConfirmationModal = () => {
  const dispatch = useDispatch();
  const props = useAppSelector(state => state.modals.confirmation);
  if (!props) {
    return null;
  }
  return (
    <Modal
      title={props.title}
      submit={
        <Button
          id="ok"
          variant="primary"
          onClick={() => {
            dispatch(props.callback());
            dispatch(HIDE_MODAL());
          }}
        >
          OK
        </Button>
      }
    >
      {props.message}
    </Modal>
  );
};
