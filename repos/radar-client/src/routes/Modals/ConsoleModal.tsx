import { Button, FormControl } from 'react-bootstrap';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../../redux/slices/toast';
import { Message } from '../Common/Message';
import { Modal } from '../Common/Modal/Modal';
import { SHOW_CONSOLE_MODAL } from '../../redux/slices/modals';
import { useAppSelector } from '../../hooks/useSelector';
import { useCallback, useEffect, useState } from 'react';
import { useDispatch } from 'react-redux';

export const ConsoleModal = () => {
  const dispatch = useDispatch();
  const [actionText, setActionText] = useState('');
  const open = useAppSelector(state => state.modals.console);
  const onKeyDown = useCallback((e: KeyboardEvent) => {
    if (e.metaKey && e.shiftKey && e.key === '1') {
      dispatch(SHOW_CONSOLE_MODAL());
    }
  }, []);
  useEffect(() => {
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('keydown', onKeyDown);
    };
  }, []);
  if (!open) {
    return null;
  }
  const onSubmit = () => {
    try {
      dispatch(CLOSE_ALL_TOASTS());
      let actions = JSON.parse(actionText);
      if (!Array.isArray(actions)) {
        actions = [actions];
      }
      for (const action of actions) {
        dispatch(action);
        dispatch(TOAST_SUCCESS({ title: `Dispatched '${action.type}' without errors.` }));
      }
    } catch (e) {
      dispatch(TOAST_ERROR({ title: 'Failed to dispatch action.', subtitle: String(e) }));
    }
  };
  return (
    <Modal title="Dispatch a redux action" submit={<Button onClick={onSubmit}>OK</Button>}>
      <Message variant="warning">Dispatching an invalid action can break the application!</Message>
      <FormControl
        autoFocus
        as="textarea"
        onChange={e => setActionText(e.target.value)}
        placeholder={
          'Type the action or actions to dispatch here.\nMake sure the actions are parseable as JSON.'
        }
        rows={6}
        value={actionText}
      />
    </Modal>
  );
};
