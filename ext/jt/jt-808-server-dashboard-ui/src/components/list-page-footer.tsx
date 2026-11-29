import { PagePagination } from "@/components/page-pagination.tsx";
import { PagePaginationControls } from "@/components/page-pagination-controls.tsx";

type ListPageFooterProps = {
  total?: number;
  page: number;
  pages: number;
  pageSize: number;
  onPageChange: (page: number) => void;
  onPageSizeChange: (pageSize: number) => void;
};

export function ListPageFooter({
  total,
  page,
  pages,
  pageSize,
  onPageChange,
  onPageSizeChange,
}: ListPageFooterProps) {
  return (
    <div className="grid w-full grid-cols-[auto_minmax(0,1fr)] items-center gap-2 @4xl/footer:grid-cols-[minmax(0,1fr)_auto_minmax(0,1fr)]">
      <p className="col-start-1 row-start-1 text-sm whitespace-nowrap text-muted">
        {total == null ? null : `共 ${total} 条`}
      </p>
      {pages > 0 ? (
        <div className="col-span-full row-start-2 @4xl/footer:col-span-1 @4xl/footer:col-start-2 @4xl/footer:row-start-1">
          <PagePagination page={page} total={pages} onChange={onPageChange} />
        </div>
      ) : null}
      <div className="col-start-2 row-start-1 min-w-0 @4xl/footer:col-start-3">
        <PagePaginationControls
          page={page}
          pageSize={pageSize}
          pages={pages}
          onPageChange={onPageChange}
          onPageSizeChange={(size) => {
            onPageSizeChange(size);
            onPageChange(1);
          }}
        />
      </div>
    </div>
  );
}
