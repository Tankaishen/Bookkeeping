import ReactECharts from 'echarts-for-react';
import type { ComparePoint } from '../../../types';

interface CompareBarProps {
  data: ComparePoint[];
}

const CompareBar: React.FC<CompareBarProps> = ({ data }) => {
  const option = {
    tooltip: {
      trigger: 'axis' as const,
      axisPointer: {
        type: 'shadow' as const,
      },
    },
    legend: {
      data: ['收入', '支出'],
      top: 0,
      left: 'center',
    },
    grid: {
      left: '3%',
      right: '4%',
      bottom: '3%',
      top: 50,
      containLabel: true,
    },
    xAxis: {
      type: 'category' as const,
      data: data.map((item) => item.month),
    },
    yAxis: {
      type: 'value' as const,
    },
    series: [
      {
        name: '收入',
        type: 'bar' as const,
        itemStyle: { color: '#52c41a' },
        data: data.map((item) => item.income),
      },
      {
        name: '支出',
        type: 'bar' as const,
        itemStyle: { color: '#ff4d4f' },
        data: data.map((item) => item.expense),
      },
    ],
  };

  return <ReactECharts option={option} style={{ height: 300 }} />;
};

export default CompareBar;
