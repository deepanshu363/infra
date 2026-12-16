import { useAppSelector } from '../../hooks/useSelector';
import { Modal } from '../Common/Modal/Modal';

export type PopupModalProps = {
  title: string;
  message: string | JSX.Element;
  margin?: number;
  width?: number;
};

/**
 * Basic modal to display a popup dialog
 *
 * @param props The component props
 * @param props.title The title of the modal
 * @param props.message The modal body
 * @param props.width The modal width
 */
export const PopupModal = () => {
  const props = useAppSelector(state => state.modals.popup);
  if (!props) {
    return null;
  }
  return (
    <Modal title={props.title} width={props.width} margin={props.margin}>
      {props.message}
    </Modal>
  );
};
