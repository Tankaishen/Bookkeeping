import { useEffect, useState, useCallback } from 'react';
import {
  Tabs,
  Tree,
  Button,
  Modal,
  Form,
  Input,
  InputNumber,
  TreeSelect,
  Popconfirm,
  Space,
  Empty,
  Spin,
  Tag,
  message,
} from 'antd';
import {
  PlusOutlined,
  EditOutlined,
  DeleteOutlined,
  MinusCircleOutlined,
} from '@ant-design/icons';
import type { TreeDataNode } from 'antd';
import { useLedgerStore } from '../stores/ledger';
import {
  getCategoryTree,
  createCategory,
  batchCreateCategories,
  updateCategory,
  deleteCategory,
} from '../api/category';
import type { Category } from '../types';

const levelLabels: Record<number, string> = {
  1: '一级',
  2: '二级',
  3: '三级',
};

interface TreeSelectOption {
  value: number;
  label: string;
  children?: TreeSelectOption[];
}

const Categories = () => {
  const currentLedger = useLedgerStore((s) => s.currentLedger);

  const [activeTab, setActiveTab] = useState<string>('expense');
  const [loading, setLoading] = useState(false);
  const [categories, setCategories] = useState<Category[]>([]);

  // Create modal
  const [createOpen, setCreateOpen] = useState(false);
  const [createLoading, setCreateLoading] = useState(false);
  const [createForm] = Form.useForm();

  // Edit modal
  const [editOpen, setEditOpen] = useState(false);
  const [editLoading, setEditLoading] = useState(false);
  const [editForm] = Form.useForm();
  const [editingCategory, setEditingCategory] = useState<Category | null>(null);

  // Batch create modal
  const [batchOpen, setBatchOpen] = useState(false);
  const [batchLoading, setBatchLoading] = useState(false);
  const [batchForm] = Form.useForm();

  const fetchCategories = useCallback(async () => {
    if (!currentLedger) return;
    setLoading(true);
    try {
      const { data } = await getCategoryTree(currentLedger.id, activeTab);
      setCategories(data.data || []);
    } catch {
      message.error('获取分类失败');
    } finally {
      setLoading(false);
    }
  }, [currentLedger, activeTab]);

  useEffect(() => {
    fetchCategories();
  }, [fetchCategories]);

  // Transform Category[] to TreeDataNode[]
  const buildTreeData = (cats: Category[]): TreeDataNode[] => {
    return cats.map((cat) => ({
      key: cat.id.toString(),
      title: (
        <Space size="small">
          <span>{cat.name}</span>
          <Tag color="blue" style={{ marginLeft: 4 }}>
            {levelLabels[cat.level] || `${cat.level}级`}
          </Tag>
          {cat.icon && <span style={{ color: '#999' }}>{cat.icon}</span>}
          <Button
            type="link"
            size="small"
            icon={<EditOutlined />}
            onClick={(e) => {
              e.stopPropagation();
              openEdit(cat);
            }}
          />
          <Popconfirm
            title="确定删除该分类？"
            description="如果存在子分类或关联账单，将无法删除"
            onConfirm={() => handleDelete(cat.id)}
            okText="删除"
            cancelText="取消"
          >
            <Button
              type="link"
              size="small"
              danger
              icon={<DeleteOutlined />}
              onClick={(e) => e.stopPropagation()}
            />
          </Popconfirm>
        </Space>
      ),
      children: cat.children ? buildTreeData(cat.children) : undefined,
    }));
  };

  // Transform Category[] to TreeSelect options
  const buildTreeSelectData = (cats: Category[]): TreeSelectOption[] => {
    return cats.map((cat) => ({
      value: cat.id,
      label: cat.name,
      children:
        cat.children && cat.children.length > 0
          ? buildTreeSelectData(cat.children)
          : undefined,
    }));
  };

  const openEdit = (cat: Category) => {
    setEditingCategory(cat);
    editForm.setFieldsValue({
      name: cat.name,
      icon: cat.icon || '',
      sort_order: cat.sort_order,
    });
    setEditOpen(true);
  };

  const handleCreate = async () => {
    if (!currentLedger) return;
    try {
      const values = await createForm.validateFields();
      setCreateLoading(true);
      await createCategory(currentLedger.id, {
        name: values.name,
        icon: values.icon || undefined,
        parent_id: values.parent_id || null,
        type: activeTab,
        sort_order: values.sort_order ?? undefined,
      });
      message.success('分类创建成功');
      setCreateOpen(false);
      createForm.resetFields();
      fetchCategories();
    } catch (err: unknown) {
      if (err && typeof err === 'object' && 'errorFields' in err) return;
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data
          ?.message || '创建失败';
      message.error(msg);
    } finally {
      setCreateLoading(false);
    }
  };

  const handleBatchCreate = async () => {
    if (!currentLedger) return;
    try {
      const values = await batchForm.validateFields();
      const items = (values.categories || []).map(
        (item: { name: string; icon?: string; parent_id?: number; sort_order?: number }) => ({
          name: item.name,
          icon: item.icon || undefined,
          parent_id: item.parent_id || null,
          type: activeTab,
          sort_order: item.sort_order ?? 0,
        })
      );
      if (items.length === 0) {
        message.warning('请至少添加一条分类');
        return;
      }
      setBatchLoading(true);
      await batchCreateCategories(currentLedger.id, items);
      message.success(`成功创建 ${items.length} 个分类`);
      setBatchOpen(false);
      batchForm.resetFields();
      fetchCategories();
    } catch (err: unknown) {
      if (err && typeof err === 'object' && 'errorFields' in err) return;
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data
          ?.message || '批量创建失败';
      message.error(msg);
    } finally {
      setBatchLoading(false);
    }
  };

  const handleEdit = async () => {
    if (!currentLedger || !editingCategory) return;
    try {
      const values = await editForm.validateFields();
      setEditLoading(true);
      await updateCategory(currentLedger.id, editingCategory.id, {
        name: values.name,
        icon: values.icon || undefined,
        sort_order: values.sort_order,
      });
      message.success('分类更新成功');
      setEditOpen(false);
      setEditingCategory(null);
      fetchCategories();
    } catch (err: unknown) {
      if (err && typeof err === 'object' && 'errorFields' in err) return;
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data
          ?.message || '更新失败';
      message.error(msg);
    } finally {
      setEditLoading(false);
    }
  };

  const handleDelete = async (id: number) => {
    if (!currentLedger) return;
    try {
      await deleteCategory(currentLedger.id, id);
      message.success('分类删除成功');
      fetchCategories();
    } catch (err: unknown) {
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data
          ?.message || '删除失败，可能存在子分类或关联账单';
      message.error(msg);
    }
  };

  if (!currentLedger) {
    return <Empty description="请先选择账本" />;
  }

  const treeData = buildTreeData(categories);
  const treeSelectData = buildTreeSelectData(categories);

  const tabItems = [
    { key: 'expense', label: '支出分类' },
    { key: 'income', label: '收入分类' },
  ];

  return (
    <div style={{ padding: 24 }}>
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          marginBottom: 16,
        }}
      >
        <h2 style={{ margin: 0 }}>分类管理</h2>
        <Space>
          <Button
            type="primary"
            icon={<PlusOutlined />}
            onClick={() => {
              createForm.resetFields();
              setCreateOpen(true);
            }}
          >
            添加分类
          </Button>
          <Button
            icon={<PlusOutlined />}
            onClick={() => {
              batchForm.resetFields();
              batchForm.setFieldsValue({ categories: [{ name: '' }] });
              setBatchOpen(true);
            }}
          >
            批量添加
          </Button>
        </Space>
      </div>

      <Tabs
        activeKey={activeTab}
        onChange={(key) => setActiveTab(key)}
        items={tabItems}
      />

      <Spin spinning={loading}>
        {treeData.length > 0 ? (
          <Tree
            treeData={treeData}
            defaultExpandAll
            selectable={false}
            blockNode
          />
        ) : (
          !loading && <Empty description="暂无分类" />
        )}
      </Spin>

      {/* Create Modal */}
      <Modal
        title="添加分类"
        open={createOpen}
        onOk={handleCreate}
        onCancel={() => setCreateOpen(false)}
        confirmLoading={createLoading}
        okText="创建"
        cancelText="取消"
      >
        <Form form={createForm} layout="vertical">
          <Form.Item
            name="name"
            label="分类名称"
            rules={[{ required: true, message: '请输入分类名称' }]}
          >
            <Input placeholder="请输入分类名称" />
          </Form.Item>
          <Form.Item name="icon" label="图标">
            <Input placeholder="可选，输入图标标识" />
          </Form.Item>
          <Form.Item name="parent_id" label="父级分类">
            <TreeSelect
              treeData={treeSelectData}
              placeholder="不选则创建顶级分类"
              allowClear
              treeDefaultExpandAll
            />
          </Form.Item>
          <Form.Item name="sort_order" label="排序">
            <InputNumber min={0} style={{ width: '100%' }} placeholder="排序值" />
          </Form.Item>
        </Form>
      </Modal>

      {/* Edit Modal */}
      <Modal
        title="编辑分类"
        open={editOpen}
        onOk={handleEdit}
        onCancel={() => {
          setEditOpen(false);
          setEditingCategory(null);
        }}
        confirmLoading={editLoading}
        okText="保存"
        cancelText="取消"
      >
        <Form form={editForm} layout="vertical">
          <Form.Item
            name="name"
            label="分类名称"
            rules={[{ required: true, message: '请输入分类名称' }]}
          >
            <Input placeholder="请输入分类名称" />
          </Form.Item>
          <Form.Item name="icon" label="图标">
            <Input placeholder="可选，输入图标标识" />
          </Form.Item>
          <Form.Item name="sort_order" label="排序">
            <InputNumber min={0} style={{ width: '100%' }} placeholder="排序值" />
          </Form.Item>
        </Form>
      </Modal>

      {/* Batch Create Modal */}
      <Modal
        title="批量添加分类"
        open={batchOpen}
        onOk={handleBatchCreate}
        onCancel={() => setBatchOpen(false)}
        confirmLoading={batchLoading}
        okText="创建"
        cancelText="取消"
        width={700}
      >
        <Form form={batchForm} autoComplete="off">
          <Form.List name="categories">
            {(fields, { add, remove }) => (
              <>
                <div
                  style={{
                    display: 'grid',
                    gridTemplateColumns: '2fr 1fr 2fr 1fr 40px',
                    gap: 8,
                    marginBottom: 8,
                    fontWeight: 500,
                  }}
                >
                  <span>分类名称</span>
                  <span>图标</span>
                  <span>父级分类</span>
                  <span>排序</span>
                  <span />
                </div>
                {fields.map(({ key, name, ...restField }) => (
                  <div
                    key={key}
                    style={{
                      display: 'grid',
                      gridTemplateColumns: '2fr 1fr 2fr 1fr 40px',
                      gap: 8,
                      marginBottom: 8,
                      alignItems: 'start',
                    }}
                  >
                    <Form.Item
                      {...restField}
                      name={[name, 'name']}
                      rules={[{ required: true, message: '请输入名称' }]}
                      style={{ marginBottom: 0 }}
                    >
                      <Input placeholder="分类名称" />
                    </Form.Item>
                    <Form.Item
                      {...restField}
                      name={[name, 'icon']}
                      style={{ marginBottom: 0 }}
                    >
                      <Input placeholder="图标" />
                    </Form.Item>
                    <Form.Item
                      {...restField}
                      name={[name, 'parent_id']}
                      style={{ marginBottom: 0 }}
                    >
                      <TreeSelect
                        treeData={treeSelectData}
                        placeholder="顶级分类"
                        allowClear
                        treeDefaultExpandAll
                      />
                    </Form.Item>
                    <Form.Item
                      {...restField}
                      name={[name, 'sort_order']}
                      style={{ marginBottom: 0 }}
                    >
                      <InputNumber min={0} style={{ width: '100%' }} placeholder="0" />
                    </Form.Item>
                    <MinusCircleOutlined
                      style={{ color: '#ff4d4f', marginTop: 8, cursor: 'pointer' }}
                      onClick={() => remove(name)}
                    />
                  </div>
                ))}
                <Button
                  type="dashed"
                  onClick={() => add()}
                  block
                  icon={<PlusOutlined />}
                >
                  添加一行
                </Button>
              </>
            )}
          </Form.List>
        </Form>
      </Modal>
    </div>
  );
};

export default Categories;
