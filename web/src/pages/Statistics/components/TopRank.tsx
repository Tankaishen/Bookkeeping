import ReactECharts from 'echarts-for-react';
import type { TopItem } from '../../../types';

interface TopRankProps {
  data: TopItem[];
}

const TopRank: React.FC<TopRankProps> = ({ data }) => {
  const sorted = [...data].sort((a, b) => a.total - b.total).slice(-10);

  const option = {
    tooltip: {
      trigger: 'axis' as const,
      axisPointer: {
        type: 'shadow' as const,
      },
    },
    grid: {
      left: '3%',
      right: '10%',
      bottom: '3%',
      containLabel: true,
    },
    xAxis: {
      type: 'value' as const,
    },
    yAxis: {
      type: 'category' as const,
      data: sorted.map((item) => item.category_name),
    },
    series: [
      {
        name: '金额',
        type: 'bar' as const,
        itemStyle: {
          color: '#1890ff',
          borderRadius: [0, 4, 4, 0],
        },
        data: sorted.map((item) => item.total),
      },
    ],
  };

  return <ReactECharts option={option} style={{ height: 300 }} />;
};

export default TopRank;
