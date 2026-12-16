import { BUILDS_TABLE_SET_FILTER } from '../../../redux/slices/builds';
import { Button, Form, InputGroup } from 'react-bootstrap';
import { FilterHelpDialogContent } from './Help/FilterHelpDialogContent';
import { FilterHelpPopupContent } from './Help/FilterHelpPopupContent';
import { MdClear, MdInfo } from 'react-icons/md';
import { SHOW_POPUP_MODAL } from '../../../redux/slices/modals';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithHover } from '../../Utility/WithHover';

export const BuildsFilter = () => {
  const dispatch = useDispatch();
  const count = useAppSelector(state => state.builds.count);
  const filter = useAppSelector(state => state.builds.filter);
  return (
    <InputGroup style={{ flexGrow: 1 }}>
      <Form.Control
        placeholder={`Search ${count} builds…`}
        autoFocus={true}
        value={filter}
        className="bg-transparent"
        style={{ position: 'relative', zIndex: 1 }}
        onChange={e => dispatch(BUILDS_TABLE_SET_FILTER((e.target as HTMLInputElement).value))}
      />
      <Button
        variant="secondary"
        style={{ padding: 0 }}
        onClick={() =>
          dispatch(
            SHOW_POPUP_MODAL({
              message: <FilterHelpDialogContent />,
              title: 'Search help',
              width: 800,
            }),
          )
        }
      >
        <MdClear
          className="text-danger"
          style={{
            cursor: 'pointer',
            display: filter.length ? 'block' : 'none',
            fontSize: 16,
            height: 34,
            left: -34,
            padding: 8,
            position: 'absolute',
            top: 0,
            width: 34,
            zIndex: 1000,
          }}
          onClick={e => {
            e.stopPropagation();
            dispatch(BUILDS_TABLE_SET_FILTER(''));
          }}
        />
        <WithHover
          trigger={
            <div style={{ padding: '6px 12px' }}>
              <MdInfo />
              <span className="hidden-sm"> Help</span>
            </div>
          }
          style={{ left: undefined, right: 80, top: 45 }}
        >
          <FilterHelpPopupContent />
        </WithHover>
      </Button>
    </InputGroup>
  );
};
