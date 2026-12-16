import highcharts from 'highcharts';
import HighchartsReact from 'highcharts-react-official';
import { chartColors } from '../../../styles/colors';
import { RootState } from '../../../redux/store';
import { TestSummary } from '../../../redux/slices/build/types';
import { useAppSelector } from '../../../hooks/useSelector';

const options: Highcharts.Options = {
  credits: { enabled: false },
  colors: chartColors,
  chart: {
    marginTop: 25,
    marginBottom: 45,
    plotBackgroundColor: undefined,
    plotBorderWidth: undefined,
    plotShadow: false,
    height: 200,
    type: 'pie',
    width: 300,
  },
  plotOptions: {
    pie: {
      cursor: 'pointer',
      dataLabels: { enabled: false },
      showInLegend: true,
    },
  },
};

type ChartProps = {
  data: (state: RootState) => TestSummary | undefined;
  name: (state: RootState) => TestSummary['Type'];
};

export const Chart = ({ data, name }: ChartProps) => {
  const _data = useAppSelector(data);
  const _name = useAppSelector(name);
  if (!_data) {
    return null;
  }
  options.title = {
    style: {
      fontSize: '13px',
    },
    text: `Test ${_name} by status`,
  };
  options.series = [
    {
      name: 'Records',
      type: 'pie',
      data: ([] as { name: string; y: number }[])
        .concat(_data.Passed ? [{ name: 'Passed', y: _data.Passed }] : [])
        .concat(_data.Pending ? [{ name: 'Pending', y: _data.Pending }] : [])
        .concat(_data.Skipped ? [{ name: 'Skipped', y: _data.Skipped }] : [])
        .concat(_data.Failed ? [{ name: 'Failed', y: _data.Failed }] : []),
    },
  ];
  return <HighchartsReact options={options} highcharts={highcharts} updateArgs={[true]} />;
};
