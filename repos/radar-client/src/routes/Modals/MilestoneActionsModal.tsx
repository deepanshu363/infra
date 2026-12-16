import { Action } from '../../redux/slices/build/types';
import { Actions } from '../Build/Milestones/Actions';
import { Modal } from '../Common/Modal/Modal';
import { useAppSelector } from '../../hooks/useSelector';

export type MilestoneActionsModalProps = {
  actions: Action[];
  type?: Action['Type'];
};

/**
 * This is a modal used to display a list of milestone actions
 */
export const MilestoneActionsModal = () => {
  const props = useAppSelector(state => state.modals.milestoneActions);
  if (!props) {
    return null;
  }
  return (
    <Modal title="Build milestone actions" margin={0} width={940}>
      <Actions />
    </Modal>
  );
};
