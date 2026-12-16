import { Button } from 'react-bootstrap';
import { DELETE_BUILD_CONFIGURATION_GROUP } from '../../../../../redux/slices/configuration';
import { MdDelete } from 'react-icons/md';
import { SHOW_CONFIRMATION_WITH_ACTION_MODAL } from '../../../../../redux/slices/modals';
import { useDispatch } from 'react-redux';
import { WithGroupProps } from '../types';

export const Delete = ({ group }: WithGroupProps) => {
  const dispatch = useDispatch();
  return (
    <Button
      aria-label="delete"
      variant="danger"
      size="sm"
      style={{ margin: -5 }}
      onClick={() =>
        dispatch(
          SHOW_CONFIRMATION_WITH_ACTION_MODAL({
            action: () => dispatch(DELETE_BUILD_CONFIGURATION_GROUP(group)),
            loading: state => state.buildConfiguration.managing,
            message: (
              <>
                You are about to delete group <code>{group.Name}</code>
              </>
            ),
            title: 'Delete build configuration group',
          }),
        )
      }
    >
      <MdDelete />
    </Button>
  );
};
