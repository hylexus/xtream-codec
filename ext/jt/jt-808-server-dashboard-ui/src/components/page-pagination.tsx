import { Pagination } from "@heroui/react";
import { FC } from "react";
import { useTranslation } from "react-i18next";

export interface PagePaginationProps {
  page: number;
  total: number;
  onChange: (page: number) => void;
}

export const PagePagination: FC<PagePaginationProps> = ({
  page,
  total,
  onChange,
}) => {
  const { t } = useTranslation();

  if (total <= 0) {
    return null;
  }

  const visiblePages =
    total <= 7
      ? Array.from({ length: total }, (_, index) => index + 1)
      : [
          1,
          ...[page - 1, page, page + 1].filter((p) => p > 1 && p < total),
          total,
        ];
  const items = visiblePages.flatMap<number | string>((p, index) => {
    const previousPage = visiblePages[index - 1] ?? p;
    const gap = p - previousPage;

    if (gap === 2) return [previousPage + 1, p];
    if (gap > 2) return [`ellipsis-${previousPage}`, p];

    return [p];
  });

  return (
    <Pagination
      aria-label={t("pagination.label")}
      className="mx-auto w-full max-w-md justify-center"
      size="sm"
    >
      <Pagination.Content className="flex w-full flex-wrap items-center justify-center gap-1">
        <Pagination.Item>
          <Pagination.Previous
            aria-label={t("pagination.previous")}
            isDisabled={page <= 1}
            onPress={() => onChange(Math.max(1, page - 1))}
          >
            <Pagination.PreviousIcon />
          </Pagination.Previous>
        </Pagination.Item>
        {items.map((item) => (
          <Pagination.Item key={item}>
            {typeof item === "number" ? (
              <Pagination.Link
                aria-label={t("pagination.page", { page: item })}
                isActive={item === page}
                onPress={() => onChange(item)}
              >
                {item}
              </Pagination.Link>
            ) : (
              <Pagination.Ellipsis />
            )}
          </Pagination.Item>
        ))}
        <Pagination.Item>
          <Pagination.Next
            aria-label={t("pagination.next")}
            isDisabled={page >= total}
            onPress={() => onChange(Math.min(total, page + 1))}
          >
            <Pagination.NextIcon />
          </Pagination.Next>
        </Pagination.Item>
      </Pagination.Content>
    </Pagination>
  );
};
