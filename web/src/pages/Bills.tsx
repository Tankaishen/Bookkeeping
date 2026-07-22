import { useEffect, useState, useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { Table, Button, Select, Cascader, DatePicker, Input, Tag, Space, Popconfirm, message, Typography } from 'antd';
import { PlusOutlined, EditOutlined, DeleteOutlined } from '@ant-design/icons';
import type { ColumnsType } from 'antd/es/table';
import dayjs from 'dayjs';
import { useLedgerStore } from '../stores/ledger';
import { listBills, deleteBill } from '../api/bill';
import { getCategoryTree } from '../api/category';
import type { Bill, Category } from '../types';

const { RangePicker } = DatePicker;
const { Text } = Typography;

const typeColorMap: Record<string, string> = {
  income: 'green',
  expense: 'red',
  transfer: 'blue',
};

const typeLabelMap: Record<string, string> = {
  income: '收入',
  expense: '支出',
  transfer: '转账',
};

interface CascaderOption {
  value: number;
  label: string;
  children?: CascaderOption[];
}

function buildCascaderOptions(categories: Category[]): CascaderOption[] {
  return categories.map((cat) => ({
    value: cat.id,
    label: cat.name,
    children: cat.children && cat.children.length > 0 ? buildCascaderOptions(cat.children) : undefined,
  }));
}

const Bills = () => {
  const navigate = useNavigate();
  const currentLedger = useLedgerStore((s) => s.currentLedger);

  const [loading, setLoading] = useState(false);
  const [bills, setBills] = useState<Bill[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize] = useState(20);

  // Filters
  const [typeFilter, setTypeFilter] = useState<string | undefined>(undefined);
  const [dateRange, setDateRange] = useState<[dayjs.Dayjs, dayjs.Dayjs] | null>(null);
  const [keyword, setKeyword] = useState('');
  const [categoryFilter, setCategoryFilter] = useState<number[]>([]);
  const [categoryOptions, setCategoryOptions] = useState<CascaderOption[]>([]);

  // Load category tree for filter
  useEffect(() => {
    if (!currentLedger) return;
    getCategoryTree(currentLedger.id)
      .then(({ data }) => {
        setCategoryOptions(buildCascaderOptions(data.data || []));
      })
      .catch(() => {
        setCategoryOptions([]);
      });
  }, [currentLedger]);

  const fetchBills = useCallback(async () => {
    if (!currentLedger) return;
    setLoading(true);
    try {
      const params: Record<string, unknown> = { page, page_size: pageSize };
      if (typeFilter) params.type = typeFilter;
      if (categoryFilter.length > 0) params.category_id = categoryFilter[categoryFilter.length - 1];
      if (dateRange) {
        params.start_date = dateRange[0].format('YYYY-MM-DD');
        params.end_date = dateRange[1].format('YYYY-MM-DD');
      }
      if (keyword.trim()) params.keyword = keyword.trim();

      const { data } = await listBills(currentLedger.id, params);
      setBills(data.data.items || []);
      setTotal(data.data.total || 0);
    } catch {
      message.error('获取账单列表失败');
    } finally {
      setLoading(false);
    }
  }, [currentLedger, page, pageSize, typeFilter, categoryFilter, dateRange, keyword]);

  useEffect(() => {
    fetchBills();
  }, [fetchBills]);

  const handleDelete = async (id: number) => {
    if (!currentLedger) return;
    try {
      await deleteBill(currentLedger.id, id);
      message.success('删除成功');
      fetchBills();
    } catch {
      message.error('删除失败');
    }
  };

  const columns: ColumnsType<Bill> = [
    {
      title: '日期',
      dataIndex: 'bill_date',
      key: 'bill_date',
      width: 120,
      render: (val: string) => dayjs(val).format('YYYY-MM-DD'),
    },
    {
      title: '类型',
      dataIndex: 'type',
      key: 'type',
      width: 80,
      render: (val: string) => <Tag color={typeColorMap[val]}>{typeLabelMap[val] || val}</Tag>,
    },
    {
      title: '分类',
      key: 'category',
      width: 120,
      render: (_: unknown, record: Bill) => record.category?.name || '-',
    },
    {
      title: '金额',
      dataIndex: 'amount',
      key: 'amount',
      width: 140,
      render: (val: number, record: Bill) => (
        <Text strong>
          {record.currency} {Number(val).toFixed(2)}
        </Text>
      ),
    },
    {
      title: '备注',
      dataIndex: 'note',
      key: 'note',
      ellipsis: true,
    },
    {
      title: '操作',
      key: 'actions',
      width: 120,
      render: (_: unknown, record: Bill) => (
        <Space>
          <Button
            type="link"
            size="small"
            icon={<EditOutlined />}
            onClick={() => navigate(`/bills/${record.id}/edit`)}
          >
            编辑
          </Button>
          <Popconfirm
            title="确认删除该账单？"
            onConfirm={() => handleDelete(record.id)}
            okText="确认"
            cancelText="取消"
          >
            <Button type="link" size="small" danger icon={<DeleteOutlined />}>
              删除
            </Button>
          </Popconfirm>
        </Space>
      ),
    },
  ];

  if (!currentLedger) {
    return (
      <div style={{ textAlign: 'center', padding: 80 }}>
        <Text type="secondary">请先选择或创建一个账本</Text>
      </div>
    );
  }

  return (
    <div>
      <div style={{ marginBottom: 16, display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: 12 }}>
        <Space wrap>
          <Select
            placeholder="类型"
            allowClear
            style={{ width: 120 }}
            value={typeFilter}
            onChange={(val) => {
              setTypeFilter(val);
              setPage(1);
            }}
            options={[
              { label: '全部', value: '' },
              { label: '收入', value: 'income' },
              { label: '支出', value: 'expense' },
              { label: '转账', value: 'transfer' },
            ]}
          />
          <Cascader
            options={categoryOptions}
            placeholder="分类"
            changeOnSelect
            allowClear
            style={{ width: 160 }}
            value={categoryFilter.length > 0 ? categoryFilter : undefined}
            onChange={(val) => {
              setCategoryFilter((val as number[]) || []);
              setPage(1);
            }}
          />
          <RangePicker
            value={dateRange}
            onChange={(dates) => {
              setDateRange(dates as [dayjs.Dayjs, dayjs.Dayjs] | null);
              setPage(1);
            }}
          />
          <Input.Search
            placeholder="搜索备注"
            allowClear
            style={{ width: 200 }}
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            onSearch={() => {
              setPage(1);
              fetchBills();
            }}
          />
        </Space>
        <Button type="primary" icon={<PlusOutlined />} onClick={() => navigate('/bills/new')}>
          新建账单
        </Button>
      </div>

      <Table<Bill>
        rowKey="id"
        columns={columns}
        dataSource={bills}
        loading={loading}
        pagination={{
          current: page,
          pageSize,
          total,
          showTotal: (t) => `共 ${t} 条`,
          onChange: (p) => setPage(p),
        }}
      />
    </div>
  );
};

export default Bills;
