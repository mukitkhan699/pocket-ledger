package com.zunari.pocketledger.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.zunari.pocketledger.R;
import com.zunari.pocketledger.models.Article;
import com.zunari.pocketledger.utils.ArticleHtml;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.ImageLoader;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

public class ArticleAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_FEATURED = 0;
    private static final int TYPE_ARTICLE = 1;

    private final List<Article> articles = new ArrayList<>();
    private final Listener listener;
    private final ImageLoader imageLoader;
    private final Context context;

    public ArticleAdapter(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        this.imageLoader = ImageLoader.get();
    }

    public void setItems(List<Article> items) {
        articles.clear();
        if (items != null) {
            articles.addAll(items);
        }
        notifyDataSetChanged();
    }

    public void addItems(List<Article> items) {
        if (items != null) {
            int start = articles.size();
            articles.addAll(items);
            notifyItemRangeInserted(start, items.size());
        }
    }

    public Article getItem(int position) {
        return articles.get(position);
    }

    public void clear() {
        articles.clear();
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        if (position == 0 && !articles.isEmpty()) {
            return TYPE_FEATURED;
        }
        return TYPE_ARTICLE;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_FEATURED) {
            return new FeaturedHolder(inflater.inflate(R.layout.item_article_featured, parent, false));
        }
        return new ArticleHolder(inflater.inflate(R.layout.item_article, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Article article = articles.get(position);
        if (holder instanceof FeaturedHolder) {
            bindFeatured((FeaturedHolder) holder, article);
        } else if (holder instanceof ArticleHolder) {
            bindArticle((ArticleHolder) holder, article);
        }
    }

    @Override
    public int getItemCount() {
        return articles.size();
    }

    private void bindFeatured(FeaturedHolder holder, Article article) {
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onArticleClick(article);
            }
        });

        bindThumbnail(holder.thumbnail, holder.placeholder, article.thumbnailUrl);

        String category = firstCategory(article);
        holder.category.setText(category);
        holder.category.setVisibility(category.isEmpty() ? View.GONE : View.VISIBLE);

        holder.title.setText(ArticleHtml.cleanTitle(article.title));
        String description = ArticleHtml.toPlainText(article.description);
        holder.description.setText(description);
        holder.description.setVisibility(description.isEmpty() ? View.GONE : View.VISIBLE);
        holder.publisher.setText(article.sourceName != null ? article.sourceName : "");
        holder.date.setText(DateUtils.dateForDisplay(article.publishedAt));
    }

    private void bindArticle(ArticleHolder holder, Article article) {
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onArticleClick(article);
            }
        });

        holder.title.setText(ArticleHtml.cleanTitle(article.title));
        String description = ArticleHtml.toPlainText(article.description);
        holder.description.setText(description);
        holder.description.setVisibility(description.isEmpty() ? View.GONE : View.VISIBLE);
        holder.publisher.setText(article.sourceName != null ? article.sourceName : "");
        holder.date.setText(DateUtils.dateForDisplay(article.publishedAt));
    }

    private void bindThumbnail(ImageView thumbnail, ImageView placeholder, String url) {
        boolean hasThumbnail = url != null && !url.isEmpty();
        placeholder.setVisibility(hasThumbnail ? View.GONE : View.VISIBLE);
        if (hasThumbnail) {
            imageLoader.load(url, thumbnail, R.drawable.ic_history);
        } else {
            thumbnail.setTag(null);
            thumbnail.setImageDrawable(null);
        }
    }

    private static String firstCategory(Article article) {
        if (article.categories == null || article.categories.isEmpty()) {
            return "";
        }
        String category = article.categories.get(0);
        return category != null ? category : "";
    }

    public interface Listener {
        void onArticleClick(Article article);
    }

    static class FeaturedHolder extends RecyclerView.ViewHolder {
        ImageView thumbnail;
        ImageView placeholder;
        TextView category;
        TextView title;
        TextView description;
        TextView publisher;
        TextView date;

        FeaturedHolder(@NonNull View itemView) {
            super(itemView);
            thumbnail = itemView.findViewById(R.id.featuredThumbnail);
            placeholder = itemView.findViewById(R.id.featuredPlaceholder);
            category = itemView.findViewById(R.id.featuredCategory);
            title = itemView.findViewById(R.id.featuredTitle);
            description = itemView.findViewById(R.id.featuredDescription);
            publisher = itemView.findViewById(R.id.featuredPublisher);
            date = itemView.findViewById(R.id.featuredDate);
        }
    }

    static class ArticleHolder extends RecyclerView.ViewHolder {
        TextView title;
        TextView description;
        TextView publisher;
        TextView date;

        ArticleHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.articleTitle);
            description = itemView.findViewById(R.id.articleDescription);
            publisher = itemView.findViewById(R.id.articlePublisher);
            date = itemView.findViewById(R.id.articleDate);
        }
    }
}
