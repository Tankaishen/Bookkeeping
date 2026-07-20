import ReactECharts from 'echarts-for-react';
import { Segmented, Empty } from 'antd';
import type { CategoryStat } from '../../../types';

interface CategoryPieProps {
  data: CategoryStat[] | null;
  level: number;
  onLevelChange: (level: number) => void;
}

const levelOptions = [
  { label: '一级分类', value: 1 },
  { label: '二级分类', value: 2 },
  { label: '三级分类', value: 3 },
];

const CategoryPie: React.FC<CategoryPieProps> = ({ data, level, onLevelChange }) => {
  const items = data || [];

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
        data: items.map((item) => ({
          name: item.category_name,
          value: item.total,
        })),
      },
    ],
  };

  return (
    <div>
      <div style={{ marginBottom: 12 }}>
        <Segmented
          options={levelOptions}
          value={level}
          onChange={(val) => onLevelChange(val as number)}
          size="small"
        />
      </div>
      {items.length > 0 ? (
        <ReactECharts option={option} style={{ height: 300 }} />
      ) : (
        <Empty description="该层级暂无支出数据" style={{ height: 300, paddingTop: 100 }} />
      )}
    </div>
  );
};

export default CategoryPie;
