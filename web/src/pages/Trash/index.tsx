import { useEffect, useState, useCallback } from 'react';
import { Table, Button, Tag, Space, Popconfirm, message, Typography, Empty } from 'antd';
import { DeleteOutlined, UndoOutlined } from '@ant-design/icons';
import type { ColumnsType } from 'antd/es/table';
import dayjs from 'dayjs';
import { useLedgerStore } from '../../stores/ledger';
import { listTrash, restoreBill, emptyTrash } from '../../api/bill';
import type { Bill } from '../../types';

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

const Trash = () => {
  const currentLedger = useLedgerStore((s) => s.currentLedger);

  const [loading, setLoading] = useState(false);
  const [bills, setBills] = useState<Bill[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize] = useState(20);
  const [emptying, setEmptying] = useState(false);

  const fetchTrash = useCallback(async () => {
    if (!currentLedger) return;
    setLoading(true);
    try {
      const { data } = await listTrash(currentLedger.id, { page, page_size: pageSize });
      setBills(data.data.items || []);
      setTotal(data.data.total || 0);
    } catch {
      message.error('获取回收站列表失败');
    } finally {
      setLoading(false);
    }
  }, [currentLedger, page, pageSize]);

  useEffect(() => {
    fetchTrash();
  }, [fetchTrash]);

  const handleRestore = async (id: number) => {
    if (!currentLedger) return;
    try {
      await restoreBill(currentLedger.id, id);
      message.success('恢复成功');
      fetchTrash();
    } catch {
      message.error('恢复失败');
    }
  };

  const handleEmptyTrash = async () => {
    if (!currentLedger) return;
    setEmptying(true);
    try {
      await emptyTrash(currentLedger.id);
      message.success('回收站已清空');
      setPage(1);
      fetchTrash();
    } catch {
      message.error('清空回收站失败');
    } finally {
      setEmptying(false);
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
      title: '删除时间',
      dataIndex: 'deleted_at',
      key: 'deleted_at',
      width: 180,
      render: (val: string | null) => (val ? dayjs(val).format('YYYY-MM-DD HH:mm') : '-'),
    },
    {
      title: '操作',
      key: 'actions',
      width: 100,
      render: (_: unknown, record: Bill) => (
        <Space>
          <Button
            type="link"
            size="small"
            icon={<UndoOutlined />}
            onClick={() => handleRestore(record.id)}
          >
            恢复
          </Button>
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
      <div style={{ marginBottom: 16, display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <Text strong style={{ fontSize: 16 }}>回收站</Text>
        <Popconfirm
          title="确认清空回收站？"
          description="此操作将永久删除回收站中的所有账单，无法恢复。"
          onConfirm={handleEmptyTrash}
          okText="确认"
          cancelText="取消"
          okButtonProps={{ danger: true }}
        >
          <Button danger icon={<DeleteOutlined />} loading={emptying} disabled={bills.length === 0}>
            清空回收站
          </Button>
        </Popconfirm>
      </div>

      <Table<Bill>
        rowKey="id"
        columns={columns}
        dataSource={bills}
        loading={loading}
        locale={{
          emptyText: <Empty description="回收站为空" />,
        }}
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

export default Trash;
