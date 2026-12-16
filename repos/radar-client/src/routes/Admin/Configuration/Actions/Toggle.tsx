import { Button } from 'react-bootstrap';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { ConfigurationType } from '../../../../redux/slices/configuration/types';
import { FaCog, FaCogs } from 'react-icons/fa';
import { TOGGLE_CONFIGURATION_TYPE } from '../../../../redux/slices/configuration';

type ToggleProps = {
  type: ConfigurationType;
};

export const Toggle = ({ type }: ToggleProps) => {
  const dispatch = useDispatch();
  const current = useAppSelector(state => state.buildConfiguration.type);
  const icons = {
    Value: <FaCog />,
    Group: <FaCogs />,
  };
  return (
    <Button
      variant="secondary"
      style={{
        margin: 0,
        ...(type === 'Value'
          ? { borderTopRightRadius: 0, borderBottomRightRadius: 0 }
          : { borderTopLeftRadius: 0, borderBottomLeftRadius: 0 }),
      }}
      onClick={() => dispatch(TOGGLE_CONFIGURATION_TYPE())}
      disabled={current === type}
    >
      {icons[type]} <span className="hidden-sm">{type}s</span>
    </Button>
  );
};
