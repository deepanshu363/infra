import { Button } from 'react-bootstrap';
import { DELETE_BUILD_CONFIGURATION_VALUE } from '../../../../../redux/slices/configuration';
import { MdDelete } from 'react-icons/md';
import { SHOW_CONFIRMATION_WITH_ACTION_MODAL } from '../../../../../redux/slices/modals';
import { useDispatch } from 'react-redux';
import { WithValueProps } from '../types';

export const Delete = ({ value }: WithValueProps) => {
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
            action: () => dispatch(DELETE_BUILD_CONFIGURATION_VALUE(value)),
            loading: state => state.buildConfiguration.managing,
            message: (
              <>
                You are about to delete value <code>{value.Key}</code>
              </>
            ),
            title: 'Delete build configuration value',
          }),
        )
      }
    >
      <MdDelete />
    </Button>
  );
};
