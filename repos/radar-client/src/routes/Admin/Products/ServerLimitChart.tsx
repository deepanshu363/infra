import highcharts from 'highcharts';
import HighchartsReact from 'highcharts-react-official';
import { arrayEqualByProp } from '../../../utilities/comparators';
import { chartColors } from '../../../styles/colors';
import { useAppSelector } from '../../../hooks/useSelector';

const options: Highcharts.Options = {
  credits: { enabled: false },
  colors: chartColors,
  chart: {
    plotBackgroundColor: undefined,
    plotBorderWidth: undefined,
    plotShadow: false,
    height: 350,
    type: 'pie',
  },
  plotOptions: {
    pie: {
      allowPointSelect: true,
      cursor: 'pointer',
      dataLabels: {
        enabled: true,
        format: '<b>{point.name}</b>: {point.percentage:.1f} %',
      },
    },
  },
  title: undefined,
};

export const ServerLimitChart = () => {
  const products = useAppSelector(
    state => state.launchpad.products.filter(p => p.Active),
    arrayEqualByProp('ProductID'),
  );

  const data = products.reduce(
    (prev, next) => {
      if (next.MaxVMSize === 'small') {
        return {
          ...prev,
          small: prev.small + 1,
        };
      } else if (next.MaxVMSize === 'medium') {
        return {
          ...prev,
          medium: prev.medium + 1,
        };
      } else if (next.MaxVMSize === 'large') {
        return {
          ...prev,
          large: prev.large + 1,
        };
      } else {
        return {
          ...prev,
          unknown: prev.unknown + 1,
        };
      }
    },
    { small: 0, medium: 0, large: 0, unknown: 0 },
  );

  options.series = [
    {
      name: 'Total',
      type: 'pie',
      data: [
        {
          name: 'Small',
          y: data.small,
        },
        {
          name: 'Medium',
          y: data.medium,
        },
        {
          name: 'Large',
          y: data.large,
        },
      ],
    },
  ];

  if (data.unknown > 0) {
    const series = options.series[0] as Highcharts.SeriesPieOptions;
    if (series.data) {
      series.data.push({
        name: 'Unknown',
        y: data.unknown,
      });
    }
  }
  return <HighchartsReact options={options} highcharts={highcharts} />;
};
