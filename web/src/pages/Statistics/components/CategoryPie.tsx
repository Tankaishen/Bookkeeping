import ReactECharts from 'echarts-for-react';
import type { CategoryStat } from '../../../types';

interface CategoryPieProps {
  data: CategoryStat[];
}

const CategoryPie: React.FC<CategoryPieProps> = ({ data }) => {
  const option = {
    tooltip: {
      trigger: 'item' as const,
      formatter: '{b}: {c} ({d}%)',
    },
    legend: {
      orient: 'vertical' as const,
      left: 'left',
      type: 'scroll' as const,
    },
    series: [
      {
        name: '分类统计',
        type: 'pie' as const,
        radius: ['40%', '70%'],
        avoidLabelOverlap: false,
        itemStyle: {
          borderRadius: 6,
          borderColor: '#fff',
          borderWidth: 2,
        },
        label: {
          show: false,
        },
        emphasis: {
          label: {
            show: true,
            fontSize: 14,
            fontWeight: 'bold' as const,
          },
        },
        data: data.map((item) => ({
          name: item.category_name,
          value: item.total,
        })),
      },
    ],
  };

  return <ReactECharts option={option} style={{ height: 300 }} />;
};

export default CategoryPie;
