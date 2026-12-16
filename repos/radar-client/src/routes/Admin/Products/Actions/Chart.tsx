import { Button } from 'react-bootstrap';
import { FaChartPie } from 'react-icons/fa';
import { useDispatch } from 'react-redux';
import { SHOW_PRODUCT_SERVER_LIMIT_CHART_MODAL } from '../../../../redux/slices/modals';

export const Chart = () => {
  const dispatch = useDispatch();
  return (
    <Button
      title="Statistics"
      variant="primary"
      style={{ marginRight: 7 }}
      onClick={() => dispatch(SHOW_PRODUCT_SERVER_LIMIT_CHART_MODAL())}
    >
      <FaChartPie /> <span className="hidden-sm">Statistics</span>
    </Button>
  );
};
